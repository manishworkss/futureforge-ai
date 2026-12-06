package com.futureforge.ai;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.futureforge.ai.dto.request.FeedbackRequest;
import com.futureforge.ai.dto.request.LoginRequest;
import com.futureforge.ai.dto.response.RoadmapResponse;
import com.futureforge.ai.entity.Roadmap;
import com.futureforge.ai.entity.RoadmapMilestone;
import com.futureforge.ai.entity.User;
import com.futureforge.ai.entity.enums.AuthProvider;
import com.futureforge.ai.entity.enums.DifficultyLevel;
import com.futureforge.ai.entity.enums.RoadmapStatus;
import com.futureforge.ai.entity.enums.Role;
import com.futureforge.ai.repository.FeedbackRepository;
import com.futureforge.ai.repository.RoadmapRepository;
import com.futureforge.ai.repository.UserRepository;
import com.futureforge.ai.service.JwtService;
import com.futureforge.ai.service.RoadmapService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
@DisplayName("Phase 1 P0 Outage, Auth EntryPoint & Roadmap State Tests")
class Phase1P0SecurityAndOutageTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RoadmapRepository roadmapRepository;

    @Autowired
    private FeedbackRepository feedbackRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private RoadmapService roadmapService;

    private User activeUser;
    private String activeJwt;

    @BeforeEach
    void setUp() {
        activeUser = userRepository.save(User.builder()
                .fullName("Phase One Engineer")
                .email("phase1@futureforge.ai")
                .passwordHash(passwordEncoder.encode("StrongPass123!"))
                .provider(AuthProvider.LOCAL)
                .emailVerified(true)
                .role(Role.USER)
                .isActive(true)
                .build());
        activeJwt = jwtService.generateAccessToken(activeUser);
    }

    @Test
    @DisplayName("Health endpoint stays publicly accessible with 200 OK")
    void healthEndpointRemainsPublic() throws Exception {
        mockMvc.perform(get("/api/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }

    @Test
    @DisplayName("Unauthenticated protected API routes return 401 JSON instead of 302 OAuth2 redirect")
    void unauthenticatedApiReturns401JsonInsteadOf302() throws Exception {
        mockMvc.perform(get("/api/domains")
                        .header("Origin", "http://localhost:3000")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:3000"))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("Authentication required"));

        mockMvc.perform(get("/api/profile")
                        .accept(MediaType.TEXT_HTML))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    @DisplayName("Unauthenticated /api/auth/me returns 401 JSON")
    void authMeUnauthenticatedReturns401() throws Exception {
        mockMvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("Authentication required"));
    }

    @Test
    @DisplayName("Invalid, blank, or inactive-user JWT on /api/auth/me returns 401 JSON (never 500 NPE)")
    void invalidJwtOnAuthMeReturns401InsteadOf500() throws Exception {
        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer invalid.jwt.token"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("Invalid or expired authentication token"));

        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer   "))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false));

        User inactive = userRepository.save(User.builder()
                .fullName("Disabled User")
                .email("disabled-phase1@futureforge.ai")
                .passwordHash(passwordEncoder.encode("StrongPass123!"))
                .provider(AuthProvider.LOCAL)
                .emailVerified(true)
                .role(Role.USER)
                .isActive(false)
                .build());
        String inactiveJwt = jwtService.generateAccessToken(inactive);

        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer " + inactiveJwt))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    @DisplayName("Valid JWT on /api/auth/me returns 200 OK with current user profile")
    void validJwtOnAuthMeReturns200() throws Exception {
        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer " + activeJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.email").value("phase1@futureforge.ai"))
                .andExpect(jsonPath("$.data.fullName").value("Phase One Engineer"));
    }

    @Test
    @DisplayName("Login with invalid credentials returns 401 Unauthorized; valid login returns 200 OK")
    void loginReturns401OnBadCredentialsAnd200OnSuccess() throws Exception {
        LoginRequest badPassword = new LoginRequest();
        badPassword.setEmail("phase1@futureforge.ai");
        badPassword.setPassword("WrongPass999!");

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(badPassword)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("Invalid email or password"));

        LoginRequest unknownEmail = new LoginRequest();
        unknownEmail.setEmail("nobody@futureforge.ai");
        unknownEmail.setPassword("WrongPass999!");

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(unknownEmail)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false));

        LoginRequest validLogin = new LoginRequest();
        validLogin.setEmail("phase1@futureforge.ai");
        validLogin.setPassword("StrongPass123!");

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validLogin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.token").isNotEmpty());
    }

    @Test
    @DisplayName("Feedback endpoint succeeds with CORS Origin (no HTTP 500 CORS crash)")
    void feedbackEndpointWorksWithCorsOrigin() throws Exception {
        FeedbackRequest req = new FeedbackRequest();
        req.setRating(5);
        req.setComments("Enterprise feedback check passed");

        mockMvc.perform(post("/api/feedback")
                        .header("Origin", "http://localhost:3000")
                        .header("Authorization", "Bearer " + activeJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:3000"))
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value("Feedback submitted successfully"));

        assertEquals(1, feedbackRepository.count());
    }

    @Test
    @DisplayName("PDF Career Export succeeds with CORS Origin and returns valid PDF bytes")
    void exportCareerReportWorksWithCorsOriginAndReturnsPdf() throws Exception {
        byte[] body = mockMvc.perform(get("/api/export/career-report")
                        .header("Origin", "http://localhost:3000")
                        .header("Authorization", "Bearer " + activeJwt))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:3000"))
                .andExpect(header().string("Content-Type", containsString("application/pdf")))
                .andReturn()
                .getResponse()
                .getContentAsByteArray();

        assertTrue(body.length > 100, "Generated PDF should be non-empty");
        String pdfHeader = new String(body, 0, 5);
        assertEquals("%PDF-", pdfHeader, "Response body must start with valid %PDF- signature");
    }

    @Test
    @DisplayName("Roadmap toggleMilestone transitions ACTIVE -> COMPLETED -> ACTIVE cleanly")
    void roadmapStatusRevertsToActiveWhenMilestoneUnchecked() {
        Roadmap roadmap = Roadmap.builder()
                .user(activeUser)
                .title("Staff Backend Track")
                .targetRole("Backend Engineer")
                .difficultyLevel(DifficultyLevel.INTERMEDIATE)
                .estimatedWeeks(2)
                .description("Focused track")
                .status(RoadmapStatus.ACTIVE)
                .build();

        RoadmapMilestone m1 = RoadmapMilestone.builder()
                .weekNumber(1)
                .title("Phase 1")
                .description("Foundations")
                .isCompleted(false)
                .sortOrder(0)
                .build();
        RoadmapMilestone m2 = RoadmapMilestone.builder()
                .weekNumber(2)
                .title("Phase 2")
                .description("Distributed Systems")
                .isCompleted(false)
                .sortOrder(1)
                .build();
        roadmap.addMilestone(m1);
        roadmap.addMilestone(m2);
        roadmap = roadmapRepository.saveAndFlush(roadmap);

        Long roadmapId = roadmap.getId();
        Long m1Id = roadmap.getMilestones().get(0).getId();
        Long m2Id = roadmap.getMilestones().get(1).getId();

        RoadmapResponse afterFirst = roadmapService.toggleMilestone(activeUser, roadmapId, m1Id);
        assertEquals(RoadmapStatus.ACTIVE, afterFirst.getStatus());

        RoadmapResponse afterAll = roadmapService.toggleMilestone(activeUser, roadmapId, m2Id);
        assertEquals(RoadmapStatus.COMPLETED, afterAll.getStatus());

        RoadmapResponse afterUncheck = roadmapService.toggleMilestone(activeUser, roadmapId, m2Id);
        assertEquals(RoadmapStatus.ACTIVE, afterUncheck.getStatus(), "Unchecking a completed milestone must revert roadmap status to ACTIVE");

        // Verify ARCHIVED roadmap preserves ARCHIVED status when milestone toggles
        roadmap.setStatus(RoadmapStatus.ARCHIVED);
        roadmapRepository.saveAndFlush(roadmap);
        RoadmapResponse afterArchiveToggle = roadmapService.toggleMilestone(activeUser, roadmapId, m2Id);
        assertEquals(RoadmapStatus.ARCHIVED, afterArchiveToggle.getStatus());
    }
}
