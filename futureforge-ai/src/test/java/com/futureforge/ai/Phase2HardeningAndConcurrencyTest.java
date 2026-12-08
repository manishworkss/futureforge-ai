package com.futureforge.ai;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.futureforge.ai.dto.request.*;
import com.futureforge.ai.entity.ChatSession;
import com.futureforge.ai.entity.OTPVerification;
import com.futureforge.ai.entity.RevokedToken;
import com.futureforge.ai.entity.User;
import com.futureforge.ai.entity.UserProfile;
import com.futureforge.ai.entity.enums.AuthProvider;
import com.futureforge.ai.entity.enums.Role;
import com.futureforge.ai.repository.*;
import com.futureforge.ai.security.oauth2.CustomOAuth2User;
import com.futureforge.ai.security.oauth2.HttpCookieOAuth2AuthorizationRequestRepository;
import com.futureforge.ai.security.oauth2.OAuth2AuthenticationFailureHandler;
import com.futureforge.ai.security.oauth2.OAuth2AuthenticationSuccessHandler;
import org.springframework.security.authentication.BadCredentialsException;
import com.futureforge.ai.service.*;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DisplayName("Phase 2 Enterprise Hardening, Concurrency & Security Suite")
class Phase2HardeningAndConcurrencyTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private UserRepository userRepository;
    @Autowired private UserProfileRepository profileRepository;
    @Autowired private OTPVerificationRepository otpRepository;
    @Autowired private RevokedTokenRepository revokedTokenRepository;
    @Autowired private ChatSessionRepository chatSessionRepository;
    @Autowired private ChatMessageRepository chatMessageRepository;
    @Autowired private DomainRecommendationRepository domainRepository;
    @Autowired private CareerAnalysisRepository careerAnalysisRepository;
    @Autowired private RoadmapRepository roadmapRepository;
    @Autowired private AssessmentAttemptRepository assessmentAttemptRepository;
    @Autowired private FeedbackRepository feedbackRepository;
    @Autowired private AuthAuditLogRepository auditLogRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JwtService jwtService;
    @Autowired private AuthRateLimiter authRateLimiter;

    @MockBean private GroqAiService groqAiService;
    @MockBean private EmailService emailService;

    private User userA;
    private User userB;
    private String jwtA;
    private String jwtB;

    @BeforeEach
    void setUp() {
        cleanDatabase();
        authRateLimiter.clearAll();

        userA = createVerifiedUser("Alice Engineer", "alice-p2@futureforge.ai", AuthProvider.LOCAL);
        userB = createVerifiedUser("Bob Reviewer", "bob-p2@futureforge.ai", AuthProvider.LOCAL);
        jwtA = jwtService.generateAccessToken(userA);
        jwtB = jwtService.generateAccessToken(userB);
    }

    @AfterEach
    void tearDown() {
        cleanDatabase();
        authRateLimiter.clearAll();
    }

    private void cleanDatabase() {
        feedbackRepository.deleteAll();
        chatMessageRepository.deleteAll();
        chatSessionRepository.deleteAll();
        roadmapRepository.deleteAll();
        assessmentAttemptRepository.deleteAll();
        careerAnalysisRepository.deleteAll();
        domainRepository.deleteAll();
        profileRepository.deleteAll();
        otpRepository.deleteAll();
        revokedTokenRepository.deleteAll();
        auditLogRepository.deleteAll();
        userRepository.deleteAll();
    }

    private User createVerifiedUser(String name, String email, AuthProvider provider) {
        User u = User.builder()
                .fullName(name)
                .email(email)
                .passwordHash(passwordEncoder.encode("SecretPass123!"))
                .provider(provider)
                .emailVerified(true)
                .role(Role.USER)
                .isActive(true)
                .tokenVersion(0)
                .build();
        u.setProfile(UserProfile.builder().user(u).education("B.S. CS").semester(5).careerGoal("Backend Engineer").build());
        return userRepository.save(u);
    }

    @Test
    @DisplayName("Profile rejects negative semester and javascript: URL XSS payloads with 400")
    void profileRejectsNegativeSemesterAndJavascriptUrl() throws Exception {
        ProfileRequest malicious = ProfileRequest.builder()
                .semester(-5)
                .education("B.Tech CS")
                .careerGoal("Security Engineer")
                .linkedinUrl("javascript:alert(1)")
                .githubUrl("https://github.com/valid-user")
                .build();

        mockMvc.perform(put("/api/profile")
                        .header("Authorization", "Bearer " + jwtA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(malicious)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.data.semester").exists())
                .andExpect(jsonPath("$.data.linkedinUrl").exists());

        ProfileRequest valid = ProfileRequest.builder()
                .semester(6)
                .education("B.Tech CS")
                .careerGoal("Platform Engineer")
                .linkedinUrl("https://linkedin.com/in/alice")
                .githubUrl("")
                .skills(List.of("Java", "Spring Boot"))
                .build();

        mockMvc.perform(put("/api/profile")
                        .header("Authorization", "Bearer " + jwtA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(valid)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.semester").value(6));
    }

    @Test
    @DisplayName("Resume upload rejects empty or invalid non-PDF bytes with 400 Bad Request (never 500)")
    void resumeUploadRejectsInvalidPdfWith400() throws Exception {
        MockMultipartFile nonPdf = new MockMultipartFile(
                "file", "fake.pdf", "application/pdf", "Not a real PDF content".getBytes(StandardCharsets.UTF_8));

        mockMvc.perform(multipart("/api/profile/upload-resume")
                        .file(nonPdf)
                        .header("Authorization", "Bearer " + jwtA))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("Uploaded file is not a valid PDF document"));

        MockMultipartFile corruptPdf = new MockMultipartFile(
                "file", "corrupt.pdf", "application/pdf", "%PDF-1.7 corrupted stream".getBytes(StandardCharsets.UTF_8));

        mockMvc.perform(multipart("/api/profile/upload-resume")
                        .file(corruptPdf)
                        .header("Authorization", "Bearer " + jwtA))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("Malformed or encrypted PDF document"));
    }

    @Test
    @DisplayName("Feedback endpoint validates rating range [1..5] cleanly with 400")
    void feedbackValidatesRatingRange() throws Exception {
        FeedbackRequest invalid = new FeedbackRequest();
        invalid.setRating(9);
        invalid.setComments("Invalid high score");

        mockMvc.perform(post("/api/feedback")
                        .header("Authorization", "Bearer " + jwtA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalid)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.data.rating").exists());
    }

    @Test
    @DisplayName("Chat IDOR returns 403 Forbidden and missing session returns 404 Not Found")
    void chatReturnsTyped403And404InsteadOf500() throws Exception {
        ChatSession session = chatSessionRepository.save(ChatSession.builder()
                .user(userA)
                .title("Private Thread")
                .build());

        mockMvc.perform(get("/api/chat/sessions/999999/messages")
                        .header("Authorization", "Bearer " + jwtA))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success").value(false));

        mockMvc.perform(get("/api/chat/sessions/" + session.getId() + "/messages")
                        .header("Authorization", "Bearer " + jwtB))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.success").value(false));

        mockMvc.perform(delete("/api/chat/sessions/" + session.getId())
                        .header("Authorization", "Bearer " + jwtB))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    @DisplayName("OTP send enforces 60s cooldown (429), stores salted hash, and blocks existing Google accounts")
    void otpSendRateLimitHashAndGoogleAccountGuard() throws Exception {
        SendOtpRequest newUserOtp = new SendOtpRequest();
        newUserOtp.setEmail("brandnew-p2@futureforge.ai");

        mockMvc.perform(post("/api/auth/send-otp")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(newUserOtp)))
                .andExpect(status().isOk());

        OTPVerification saved = otpRepository.findTopByEmailOrderByCreatedAtDesc("brandnew-p2@futureforge.ai").orElseThrow();
        assertTrue(saved.getOtp().matches("^[0-9a-f]{32}:[0-9a-f]{64}$"), "OTP must be salted SHA-256 hashed in DB");

        // Immediate resend blocked with 429
        mockMvc.perform(post("/api/auth/send-otp")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(newUserOtp)))
                .andExpect(status().isTooManyRequests());

        // Existing GOOGLE user cannot be registered over via OTP
        createVerifiedUser("Google User", "sso-user@futureforge.ai", AuthProvider.GOOGLE);
        SendOtpRequest googleTakeoverAttempt = new SendOtpRequest();
        googleTakeoverAttempt.setEmail("sso-user@futureforge.ai");

        mockMvc.perform(post("/api/auth/send-otp")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(googleTakeoverAttempt)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Logout revokes JWT immediately (401 on reuse) and assessment tokens cannot authenticate API")
    void logoutRevokesJwtAndAssessmentTokenCannotAuthenticate() throws Exception {
        mockMvc.perform(post("/api/auth/logout")
                        .header("Authorization", "Bearer " + jwtA))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer " + jwtA))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Authentication token has been revoked"));

        String assessmentToken = jwtService.generateAssessmentToken(userB.getEmail(), "Backend", List.of(0, 1, 2));
        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer " + assessmentToken))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Assessment token is single-use and rejects cross-user / tampered submissions with 400")
    void assessmentTokenEnforcesSingleUseAndRejectsTampering() throws Exception {
        String assessmentToken = jwtService.generateAssessmentToken(userA.getEmail(), "Java", List.of(1, 2));

        AssessmentSubmitRequest crossUserReq = new AssessmentSubmitRequest();
        crossUserReq.setAssessmentToken(assessmentToken);
        crossUserReq.setDomain("Java");
        crossUserReq.setAnswers(List.of(1, 2));

        // User B trying User A's token -> 400 (never 500)
        mockMvc.perform(post("/api/assessment/submit")
                        .header("Authorization", "Bearer " + jwtB)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(crossUserReq)))
                .andExpect(status().isBadRequest());

        // User A valid 1st submission -> 200 OK
        mockMvc.perform(post("/api/assessment/submit")
                        .header("Authorization", "Bearer " + jwtA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(crossUserReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.score").value(2));

        // User A replay submission -> 400 Bad Request
        mockMvc.perform(post("/api/assessment/submit")
                        .header("Authorization", "Bearer " + jwtA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(crossUserReq)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Assessment token has already been submitted"));
    }

    @Test
    @DisplayName("Login rate limiter locks repeated bad attempts with 429")
    void loginRateLimiterTriggers429AfterRepeatedFailures() throws Exception {
        LoginRequest badReq = new LoginRequest();
        badReq.setEmail("alice-p2@futureforge.ai");
        badReq.setPassword("WrongPass!");

        for (int i = 0; i < 10; i++) {
            mockMvc.perform(post("/api/auth/login")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(badReq)))
                    .andExpect(status().isUnauthorized());
        }

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(badReq)))
                .andExpect(status().isTooManyRequests());
    }

    @Test
    @DisplayName("OAuth2 success handler puts JWT in URL fragment (#token=) rather than query parameter")
    void oauth2SuccessHandlerUsesUrlFragment() throws Exception {
        OAuth2AuthenticationSuccessHandler handler = new OAuth2AuthenticationSuccessHandler(
                jwtService,
                new HttpCookieOAuth2AuthorizationRequestRepository()
        );
        ReflectionTestUtils.setField(handler, "redirectUri", "http://localhost:3000/oauth2/redirect");

        CustomOAuth2User principal = new CustomOAuth2User(userA, Map.of("email", userA.getEmail()));
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();

        handler.onAuthenticationSuccess(request, response, new TestingAuthenticationToken(principal, null));
        String redirectedUrl = response.getRedirectedUrl();

        assertNotNull(redirectedUrl);
        assertTrue(redirectedUrl.startsWith("http://localhost:3000/oauth2/redirect#token="),
                "JWT must be placed in URL fragment to avoid query string leakage: " + redirectedUrl);
        assertTrue(redirectedUrl.contains("&refreshToken="),
                "OAuth2 redirect must include refreshToken in fragment: " + redirectedUrl);
        assertFalse(redirectedUrl.contains("?token="));

        OAuth2AuthenticationFailureHandler failureHandler = new OAuth2AuthenticationFailureHandler(
                new HttpCookieOAuth2AuthorizationRequestRepository()
        );
        ReflectionTestUtils.setField(failureHandler, "redirectUri", "http://localhost:3000/oauth2/redirect");
        MockHttpServletResponse failResp = new MockHttpServletResponse();
        failureHandler.onAuthenticationFailure(request, failResp,
                new BadCredentialsException("Simulated internal SQL stack trace"));
        String failUrl = failResp.getRedirectedUrl();
        assertNotNull(failUrl);
        assertTrue(failUrl.startsWith("http://localhost:3000/oauth2/redirect#error="),
                "OAuth2 failure must use fragment rather than query param: " + failUrl);
        assertFalse(failUrl.contains("?error="));
        assertFalse(failUrl.contains("SQL"), "OAuth2 failure must sanitize raw exception message");
    }

    @Test
    @DisplayName("No active database transaction/connection is held during Groq AI calls across all 4 workflows")
    void noDatabaseTransactionActiveDuringGroqCalls() throws Exception {
        AtomicBoolean txActiveDuringAi = new AtomicBoolean(false);

        when(groqAiService.chatAsJson(anyString(), anyString())).thenAnswer(invocation -> {
            if (TransactionSynchronizationManager.isActualTransactionActive()) {
                txActiveDuringAi.set(true);
            }
            String sys = invocation.getArgument(0);
            if (sys.contains("recommend the top 3")) {
                return "{\"recommendations\":[{\"domainName\":\"Cloud Engineering\",\"matchReasoning\":\"Strong backend\",\"matchPercentage\":85,\"topRoles\":[\"Cloud Engineer\"]}]}";
            }
            if (sys.contains("careerFitScore")) {
                return "{\"careerFitScore\":\"82/100\",\"analysisResult\":\"Ready\",\"strengths\":[\"Java\"],\"weaknesses\":[\"K8s\"],\"recommendations\":[\"Learn K8s\"]}";
            }
            return "{\"title\":\"Backend Roadmap\",\"description\":\"Focused\",\"difficultyLevel\":\"INTERMEDIATE\",\"estimatedWeeks\":1,\"milestones\":[{\"weekNumber\":1,\"title\":\"Basics\",\"description\":\"Learn\",\"resources\":\"https://docs.oracle.com\"}]}";
        });

        when(groqAiService.chatWithHistory(anyList())).thenAnswer(invocation -> {
            if (TransactionSynchronizationManager.isActualTransactionActive()) {
                txActiveDuringAi.set(true);
            }
            return "Mentor guidance without holding a DB lock.";
        });

        mockMvc.perform(post("/api/domains/recommend").header("Authorization", "Bearer " + jwtA))
                .andExpect(status().isOk());
        assertFalse(txActiveDuringAi.get(), "Domain recommendation must NOT hold DB tx during Groq call");

        CareerAnalysisRequest caReq = new CareerAnalysisRequest("Cloud Engineer", "");
        mockMvc.perform(post("/api/career/analyze")
                        .header("Authorization", "Bearer " + jwtA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(caReq)))
                .andExpect(status().isOk());
        assertFalse(txActiveDuringAi.get(), "Career analysis must NOT hold DB tx during Groq call");

        RoadmapRequest rmReq = RoadmapRequest.builder().targetRole("Cloud Engineer").desiredWeeks(1).build();
        mockMvc.perform(post("/api/roadmaps/generate")
                        .header("Authorization", "Bearer " + jwtA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(rmReq)))
                .andExpect(status().isOk());
        assertFalse(txActiveDuringAi.get(), "Roadmap generation must NOT hold DB tx during Groq call");

        ChatMessageRequest chatReq = new ChatMessageRequest();
        chatReq.setContent("How do I tune HikariCP?");
        mockMvc.perform(post("/api/chat/send")
                        .header("Authorization", "Bearer " + jwtA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(chatReq)))
                .andExpect(status().isOk());
        assertFalse(txActiveDuringAi.get(), "Mentor chat must NOT hold DB tx during Groq call");
    }

    @Test
    @DisplayName("Malformed JSON request returns 400 without leaking raw Jackson stack message")
    void malformedJsonReturnsSafe400() throws Exception {
        mockMvc.perform(post("/api/chat/send")
                        .header("Authorization", "Bearer " + jwtA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{broken json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message", containsString("Invalid or malformed JSON")))
                .andExpect(jsonPath("$.message", not(containsString("JsonParseException"))));

        mockMvc.perform(get("/api/chat/sessions/not-a-number/messages")
                        .header("Authorization", "Bearer " + jwtA))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));
    }
}
