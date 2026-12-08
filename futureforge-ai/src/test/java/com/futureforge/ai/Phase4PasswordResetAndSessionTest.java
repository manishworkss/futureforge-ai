package com.futureforge.ai;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.futureforge.ai.dto.request.LoginRequest;
import com.futureforge.ai.dto.request.ResetPasswordRequest;
import com.futureforge.ai.dto.request.SendOtpRequest;
import com.futureforge.ai.entity.User;
import com.futureforge.ai.entity.enums.AuthProvider;
import com.futureforge.ai.entity.enums.Role;
import com.futureforge.ai.repository.AuthAuditLogRepository;
import com.futureforge.ai.repository.OTPVerificationRepository;
import com.futureforge.ai.repository.RevokedTokenRepository;
import com.futureforge.ai.repository.UserRepository;
import com.futureforge.ai.security.oauth2.CustomOAuth2UserService;
import com.futureforge.ai.service.AuthRateLimiter;
import com.futureforge.ai.service.EmailService;
import com.futureforge.ai.service.JwtService;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserRequest;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.OAuth2AccessToken;
import org.springframework.security.oauth2.core.user.DefaultOAuth2User;
import org.springframework.test.util.AopTestUtils;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DisplayName("Phase 4 Password Reset Flow & Token Version Invalidation Suite")
class Phase4PasswordResetAndSessionTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private UserRepository userRepository;
    @Autowired private OTPVerificationRepository otpRepository;
    @Autowired private RevokedTokenRepository revokedTokenRepository;
    @Autowired private AuthAuditLogRepository auditLogRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JwtService jwtService;
    @Autowired private AuthRateLimiter authRateLimiter;
    @Autowired private CustomOAuth2UserService customOAuth2UserService;

    @MockBean private EmailService emailService;

    private User localUser;
    private String oldJwt;

    @BeforeEach
    void setUp() {
        cleanDb();
        authRateLimiter.clearAll();
        localUser = userRepository.save(User.builder()
                .fullName("Reset Tester")
                .email("reset-p4@futureforge.ai")
                .passwordHash(passwordEncoder.encode("OldPassword123!"))
                .provider(AuthProvider.LOCAL)
                .emailVerified(true)
                .role(Role.USER)
                .isActive(true)
                .tokenVersion(0)
                .build());
        oldJwt = jwtService.generateAccessToken(localUser);
    }

    @AfterEach
    void tearDown() {
        cleanDb();
        authRateLimiter.clearAll();
    }

    private void cleanDb() {
        otpRepository.deleteAll();
        revokedTokenRepository.deleteAll();
        auditLogRepository.deleteAll();
        userRepository.deleteAll();
    }

    @Test
    @DisplayName("Forgot password avoids user enumeration and reset-password invalidates all prior JWTs")
    void forgotAndResetPasswordFlowRevokesPriorSessions() throws Exception {
        // Unknown email still receives generic 200 without sending email (anti-enumeration)
        SendOtpRequest unknownReq = new SendOtpRequest();
        unknownReq.setEmail("missing-user@futureforge.ai");
        mockMvc.perform(post("/api/auth/forgot-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(unknownReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
        verify(emailService, never()).sendOtpEmail(eq("missing-user@futureforge.ai"), anyString());

        // Registered LOCAL email receives OTP email
        SendOtpRequest validReq = new SendOtpRequest();
        validReq.setEmail("reset-p4@futureforge.ai");
        mockMvc.perform(post("/api/auth/forgot-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        ArgumentCaptor<String> otpCaptor = ArgumentCaptor.forClass(String.class);
        verify(emailService, timeout(2000)).sendOtpEmail(eq("reset-p4@futureforge.ai"), otpCaptor.capture());
        String sentOtp = otpCaptor.getValue();
        assertEquals(6, sentOtp.length());

        // Reset password using captured OTP
        ResetPasswordRequest resetReq = ResetPasswordRequest.builder()
                .email("reset-p4@futureforge.ai")
                .otp(sentOtp)
                .newPassword("NewSecurePass456!")
                .confirmPassword("NewSecurePass456!")
                .build();
        mockMvc.perform(post("/api/auth/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(resetReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        // Previously issued JWT must now fail with 401 due to tokenVersion increment
        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer " + oldJwt))
                .andExpect(status().isUnauthorized());

        // Old password must fail; new password must succeed
        LoginRequest oldLogin = new LoginRequest();
        oldLogin.setEmail("reset-p4@futureforge.ai");
        oldLogin.setPassword("OldPassword123!");
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(oldLogin)))
                .andExpect(status().isUnauthorized());

        LoginRequest newLogin = new LoginRequest();
        newLogin.setEmail("reset-p4@futureforge.ai");
        newLogin.setPassword("NewSecurePass456!");
        String loginResp = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(newLogin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.token").isNotEmpty())
                .andExpect(jsonPath("$.data.refreshToken").isNotEmpty())
                .andReturn().getResponse().getContentAsString();

        String accessToken = objectMapper.readTree(loginResp).path("data").path("token").asText();
        String refreshToken = objectMapper.readTree(loginResp).path("data").path("refreshToken").asText();

        // Refresh token must NOT be accepted as a Bearer API access token
        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer " + refreshToken))
                .andExpect(status().isUnauthorized());

        // Exchange refreshToken for rotated pair
        String refreshResp = mockMvc.perform(post("/api/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"" + refreshToken + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.token").isNotEmpty())
                .andExpect(jsonPath("$.data.refreshToken").isNotEmpty())
                .andReturn().getResponse().getContentAsString();

        String rotatedAccess = objectMapper.readTree(refreshResp).path("data").path("token").asText();
        String rotatedRefresh = objectMapper.readTree(refreshResp).path("data").path("refreshToken").asText();
        assertNotEquals(refreshToken, rotatedRefresh, "Refresh token must rotate on exchange");

        // Replaying consumed refreshToken must fail with 401
        mockMvc.perform(post("/api/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"" + refreshToken + "\"}"))
                .andExpect(status().isUnauthorized());

        // Logout with optional refreshToken revokes BOTH tokens immediately
        mockMvc.perform(post("/api/auth/logout")
                        .header("Authorization", "Bearer " + rotatedAccess)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"" + rotatedRefresh + "\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer " + rotatedAccess))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"" + rotatedRefresh + "\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("CustomOAuth2UserService linking verified LOCAL user keeps LOCAL provider and password reset")
    void oauthLinkingPreservesLocalProviderAndHealthControllerDownReturns503() throws Exception {
        ClientRegistration registration = ClientRegistration.withRegistrationId("google")
                .clientId("cid")
                .clientSecret("csec")
                .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
                .redirectUri("http://localhost/cb")
                .authorizationUri("https://accounts.google.com/o/oauth2/v2/auth")
                .tokenUri("https://oauth2.googleapis.com/token")
                .userInfoUri("https://openidconnect.googleapis.com/v1/userinfo")
                .userNameAttributeName("sub")
                .build();
        OAuth2AccessToken accessToken = new OAuth2AccessToken(
                OAuth2AccessToken.TokenType.BEARER, "fake-access", Instant.now(), Instant.now().plusSeconds(300));
        OAuth2UserRequest userRequest = new OAuth2UserRequest(registration, accessToken);
        DefaultOAuth2User oauthUser = new DefaultOAuth2User(
                List.of(),
                Map.of("sub", "google-linked-sub-99", "email", "reset-p4@futureforge.ai", "name", "Reset Tester"),
                "sub"
        );

        Object targetService = AopTestUtils.getTargetObject(customOAuth2UserService);
        ReflectionTestUtils.invokeMethod(targetService, "processOAuth2User", userRequest, oauthUser);

        User reloaded = userRepository.findByEmail("reset-p4@futureforge.ai").orElseThrow();
        assertEquals(AuthProvider.LOCAL, reloaded.getProvider(),
                "Linking Google to verified LOCAL user must preserve AuthProvider.LOCAL");
        assertEquals("google-linked-sub-99", reloaded.getProviderId());

        SendOtpRequest resetOtpReq = new SendOtpRequest();
        resetOtpReq.setEmail("reset-p4@futureforge.ai");
        mockMvc.perform(post("/api/auth/forgot-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(resetOtpReq)))
                .andExpect(status().isOk());

        verify(emailService, timeout(2000)).sendOtpEmail(eq("reset-p4@futureforge.ai"), anyString());

        JdbcTemplate failingJdbc = mock(JdbcTemplate.class);
        when(failingJdbc.queryForObject("SELECT 1", Integer.class)).thenThrow(new RuntimeException("DB connection refused"));
        com.futureforge.ai.controller.HealthController degraded = new com.futureforge.ai.controller.HealthController(failingJdbc);
        assertEquals(503, degraded.healthCheck().getStatusCode().value());
        assertEquals("DOWN", degraded.healthCheck().getBody().get("database"));
    }
}
