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
import com.futureforge.ai.service.AuthRateLimiter;
import com.futureforge.ai.service.EmailService;
import com.futureforge.ai.service.JwtService;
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
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(newLogin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.token").isNotEmpty());
    }
}
