package com.futureforge.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.futureforge.ai.dto.request.CodeEvaluationRequest;
import com.futureforge.ai.dto.request.RoadmapRequest;
import com.futureforge.ai.dto.response.DomainRecommendationResponse;
import com.futureforge.ai.dto.response.RoadmapResponse;
import com.futureforge.ai.entity.CareerAnalysis;
import com.futureforge.ai.entity.Roadmap;
import com.futureforge.ai.entity.RoadmapMilestone;
import com.futureforge.ai.entity.User;
import com.futureforge.ai.entity.UserProfile;
import com.futureforge.ai.entity.enums.AuthProvider;
import com.futureforge.ai.entity.enums.DifficultyLevel;
import com.futureforge.ai.entity.enums.RoadmapStatus;
import com.futureforge.ai.entity.enums.Role;
import com.futureforge.ai.repository.*;
import com.futureforge.ai.service.*;
import com.futureforge.ai.util.AiJsonParser;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DisplayName("Phase 3 AI Calibration, Schema Contracts & Export Formatting Suite")
class Phase3AiCalibrationAndExportTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private AiJsonParser aiJsonParser;
    @Autowired private UserRepository userRepository;
    @Autowired private UserProfileRepository profileRepository;
    @Autowired private CareerAnalysisRepository careerAnalysisRepository;
    @Autowired private DomainRecommendationRepository domainRepository;
    @Autowired private RoadmapRepository roadmapRepository;
    @Autowired private AssessmentAttemptRepository assessmentAttemptRepository;
    @Autowired private AiInteractionTelemetryRepository telemetryRepository;
    @Autowired private RevokedTokenRepository revokedTokenRepository;
    @Autowired private AuthRateLimiter authRateLimiter;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JwtService jwtService;
    @Autowired private DomainRecommendationService domainService;
    @Autowired private RoadmapService roadmapService;

    @MockBean private GroqAiService groqAiService;

    private User testUser;
    private String jwt;

    @BeforeEach
    void setUp() {
        authRateLimiter.clearAll();
        cleanDb();
        testUser = User.builder()
                .fullName("  ") // Also verifies null/blank fullName fallback in PDF export
                .email("phase3@futureforge.ai")
                .passwordHash(passwordEncoder.encode("StrongPass123!"))
                .provider(AuthProvider.LOCAL)
                .emailVerified(true)
                .role(Role.USER)
                .isActive(true)
                .tokenVersion(0)
                .build();
        testUser.setProfile(UserProfile.builder()
                .user(testUser)
                .education("B.Tech CS")
                .semester(6)
                .careerGoal("Cloud Engineer")
                .skillsJson("[\"Java\",\"Spring Boot\",\"Docker\"]")
                .interestsJson("[\"Cloud\",\"Distributed Systems\"]")
                .build());
        testUser = userRepository.save(testUser);
        jwt = jwtService.generateAccessToken(testUser);
    }

    @AfterEach
    void tearDown() {
        cleanDb();
    }

    private void cleanDb() {
        assessmentAttemptRepository.deleteAll();
        telemetryRepository.deleteAll();
        roadmapRepository.deleteAll();
        careerAnalysisRepository.deleteAll();
        domainRepository.deleteAll();
        profileRepository.deleteAll();
        revokedTokenRepository.deleteAll();
        userRepository.deleteAll();
    }

    @Test
    @DisplayName("AiJsonParser strips Markdown code fences and parses string lists cleanly")
    void aiJsonParserHandlesMarkdownFencesAndArrays() {
        String fenced = "Here is your output:\n```json\n{\"status\":\"OK\",\"count\":3}\n```\nHave a nice day!";
        JsonNode node = aiJsonParser.parseTree(fenced, "sample");
        assertEquals("OK", node.get("status").asText());
        assertEquals(3, node.get("count").asInt());

        List<String> list = aiJsonParser.parseStringList("[\"Java\", \"Spring Boot\", \"Kubernetes\"]");
        assertEquals(List.of("Java", "Spring Boot", "Kubernetes"), list);
    }

    @Test
    @DisplayName("PDF export formats arrays cleanly (no raw JSON brackets) and guards blank names")
    void pdfExportFormatsCleanlyWithoutRawJson() throws Exception {
        careerAnalysisRepository.save(CareerAnalysis.builder()
                .user(testUser)
                .analysisInput("Cloud Platform Engineer")
                .careerFitScore("84/100")
                .analysisResult("Strong foundational backend skills with clear container readiness.")
                .strengths("[\"Strong Java concurrency\",\"Clean REST API architecture\"]")
                .weaknesses("[\"Needs Terraform IaC practice\"]")
                .recommendations("[\"Build multi-region Kubernetes cluster\"]")
                .build());

        Roadmap roadmap = Roadmap.builder()
                .user(testUser)
                .targetRole("Cloud Platform Engineer")
                .title("Cloud Track")
                .difficultyLevel(DifficultyLevel.INTERMEDIATE)
                .estimatedWeeks(1)
                .status(RoadmapStatus.ACTIVE)
                .build();
        roadmap.addMilestone(RoadmapMilestone.builder()
                .weekNumber(1)
                .title("Kubernetes Core")
                .description("Master Pods and Deployments")
                .resources("https://kubernetes.io/docs/home/")
                .isCompleted(true)
                .sortOrder(0)
                .build());
        roadmapRepository.save(roadmap);

        byte[] pdfBytes = mockMvc.perform(get("/api/export/career-report")
                        .header("Authorization", "Bearer " + jwt))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsByteArray();

        try (PDDocument doc = Loader.loadPDF(pdfBytes)) {
            String extracted = new PDFTextStripper().getText(doc);
            assertTrue(extracted.contains("Full Name: Not Provided"));
            assertTrue(extracted.contains("Acquired Tech Stack: Java, Spring Boot, Docker"));
            assertTrue(extracted.contains("Strong Java concurrency"));
            assertFalse(extracted.contains("[\"Strong Java concurrency\""),
                    "PDF must format array items cleanly without raw JSON serialization");
        }
    }

    @Test
    @DisplayName("Domain recommendation parses Markdown-wrapped AI JSON and clamps matchPercentage to [0..100]")
    void domainRecommendationNormalizesFencedAndOutOfBoundsScores() {
        String fenced = """
                ```json
                {
                  "recommendations": [
                    {
                      "domainName": "Cloud Engineering",
                      "matchReasoning": "Matches Java + Docker skills",
                      "matchPercentage": 140,
                      "topRoles": ["Platform Engineer"]
                    }
                  ]
                }
                ```
                """;
        when(groqAiService.chatAsJson(anyString(), anyString())).thenReturn(fenced);

        DomainRecommendationResponse res = domainService.recommendDomain(testUser);
        assertNotNull(res.getId());
        assertEquals(1, res.getRecommendations().size());
        assertEquals(100, res.getRecommendations().get(0).getMatchPercentage());
    }

    @Test
    @DisplayName("Roadmap rejects 0-milestone corrupted fallback with 502 and normalizes JSON array resources")
    void roadmapRejectsCorruptEmptyMilestonesAndFormatsArrayResources() {
        when(groqAiService.chatAsJson(anyString(), anyString())).thenReturn("{\"title\":\"Broken\",\"milestones\":[]}");

        RoadmapRequest req = RoadmapRequest.builder().targetRole("SRE").desiredWeeks(4).build();
        assertThrows(com.futureforge.ai.exception.UpstreamServiceException.class,
                () -> roadmapService.generateRoadmap(testUser, req));
        assertEquals(0, roadmapRepository.count(), "Broken 0-milestone roadmap must NOT be persisted");

        String validJsonWithArrayResources = """
                {
                  "title": "SRE Track",
                  "description": "Production reliability",
                  "difficultyLevel": "ADVANCED",
                  "estimatedWeeks": 1,
                  "milestones": [
                    {
                      "weekNumber": 1,
                      "title": "SLOs and Observability",
                      "description": "Prometheus and OpenTelemetry",
                      "resources": ["https://prometheus.io/docs/", "https://opentelemetry.io/docs/"]
                    }
                  ]
                }
                """;
        when(groqAiService.chatAsJson(anyString(), anyString())).thenReturn(validJsonWithArrayResources);

        RoadmapResponse created = roadmapService.generateRoadmap(testUser, req);
        assertEquals(1, created.getMilestones().size());
        assertTrue(created.getMilestones().get(0).getResources().contains("1. https://prometheus.io/docs/"));
        assertTrue(created.getMilestones().get(0).getResources().contains("2. https://opentelemetry.io/docs/"));
    }

    @Test
    @DisplayName("Assessment generation validates 10 MCQs + 2 coding + bounds, retrying invalid first attempt")
    void assessmentValidatesStrictContractAndRetriesOnce() throws Exception {
        String brokenFirst = "{\"mcqs\":[{\"question\":\"Q1\",\"options\":[\"A\",\"B\"],\"correctOptionIndex\":9,\"difficulty\":\"easy\"}],\"coding\":[]}";
        String validSecond = buildValid10McqAssessmentJson();

        when(groqAiService.chatAsJson(anyString(), anyString()))
                .thenReturn(brokenFirst)
                .thenReturn(validSecond);

        mockMvc.perform(get("/api/assessment/generate")
                        .param("domain", "Backend Systems")
                        .header("Authorization", "Bearer " + jwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.mcqs.length()").value(10))
                .andExpect(jsonPath("$.data.coding.length()").value(2))
                .andExpect(jsonPath("$.data.assessmentToken").isNotEmpty())
                .andExpect(jsonPath("$.data.mcqs[0].correctOptionIndex").value(-1));

        verify(groqAiService, times(2)).chatAsJson(anyString(), anyString());
    }

    @Test
    @DisplayName("Evaluate code validates @Valid body, deserializes correct/isCorrect, and sends standalone harness prompt")
    void evaluateCodeValidatesInputAndCalibratesPrompt() throws Exception {
        // Missing fields -> 400 Bad Request
        CodeEvaluationRequest invalid = CodeEvaluationRequest.builder().taskTitle("").taskDescription("").codeSnippet("").build();
        mockMvc.perform(post("/api/assessment/evaluate-code")
                        .header("Authorization", "Bearer " + jwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalid)))
                .andExpect(status().isBadRequest());

        JsonNode benchmark = objectMapper.readTree(new ClassPathResource("ai-eval/golden_benchmark.json")
                .getInputStream().readAllBytes());
        JsonNode validCodeCase = benchmark.get("codeCases").get(0);

        when(groqAiService.chatAsJson(anyString(), anyString()))
                .thenReturn("```json\n{\"isCorrect\": true, \"compilerOutput\": \"All 5/5 passed\", \"feedback\": \"Clean O(N) solution.\"}\n```");

        CodeEvaluationRequest validReq = CodeEvaluationRequest.builder()
                .taskTitle(validCodeCase.get("title").asText())
                .taskDescription(validCodeCase.get("description").asText())
                .codeSnippet(validCodeCase.get("code").asText())
                .build();

        mockMvc.perform(post("/api/assessment/evaluate-code")
                        .header("Authorization", "Bearer " + jwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.correct").value(true))
                .andExpect(jsonPath("$.data.compilerOutput", containsString("5/5 passed")));

        ArgumentCaptor<String> sysCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> userCaptor = ArgumentCaptor.forClass(String.class);
        verify(groqAiService).chatAsJson(sysCaptor.capture(), userCaptor.capture());

        assertTrue(sysCaptor.getValue().contains("Mentally wrap standalone methods inside a synthetic harness"));
        assertTrue(userCaptor.getValue().contains("<candidate_code>"));
    }

    @Test
    @DisplayName("Adversarial resume injection is neutralized inside delimited tags")
    void adversarialResumeInjectionSanitized() throws Exception {
        String benchmarkRaw = new String(new ClassPathResource("ai-eval/golden_benchmark.json")
                .getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        String maliciousResume = objectMapper.readTree(benchmarkRaw).get("adversarialResume").asText();

        AiOrchestrationService orchestration = new AiOrchestrationService(groqAiService, null, careerAnalysisRepository, roadmapRepository, null);
        when(groqAiService.chatAsJson(anyString(), anyString())).thenReturn("{\"bio\":\"Clean\"}");

        orchestration.parseResumeToProfile(maliciousResume);

        ArgumentCaptor<String> userCaptor = ArgumentCaptor.forClass(String.class);
        verify(groqAiService).chatAsJson(anyString(), userCaptor.capture());
        String sent = userCaptor.getValue();

        assertTrue(sent.contains("<resume_text>"));
        assertTrue(sent.contains("[REDACTED_PROMPT_OVERRIDE]"));
    }

    @Test
    @DisplayName("Health endpoint probes DB connectivity and CareerAnalysis delete enforces ownership")
    void healthProbeAndCareerAnalysisDeleteWork() throws Exception {
        mockMvc.perform(get("/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.database").value("UP"));

        CareerAnalysis own = careerAnalysisRepository.save(CareerAnalysis.builder()
                .user(testUser)
                .analysisInput("Backend Engineer")
                .careerFitScore("80/100")
                .analysisResult("Solid foundation.")
                .build());

        User intruder = userRepository.save(User.builder()
                .fullName("Intruder")
                .email("intruder-p3@futureforge.ai")
                .passwordHash(passwordEncoder.encode("StrongPass123!"))
                .provider(AuthProvider.LOCAL)
                .emailVerified(true)
                .role(Role.USER)
                .isActive(true)
                .tokenVersion(0)
                .build());
        String intruderJwt = jwtService.generateAccessToken(intruder);

        mockMvc.perform(delete("/api/career/analyses/" + own.getId())
                        .header("Authorization", "Bearer " + intruderJwt))
                .andExpect(status().isNotFound());

        mockMvc.perform(delete("/api/career/analyses/" + own.getId())
                        .header("Authorization", "Bearer " + jwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        assertFalse(careerAnalysisRepository.existsById(own.getId()));
    }

    @Test
    @DisplayName("Assessment submit persists attempt history and generate enforces hourly rate limit")
    void assessmentHistoryPersistedAndGenerateRateLimited() throws Exception {
        when(groqAiService.chatAsJson(anyString(), anyString()))
                .thenReturn(buildValid10McqAssessmentJson());

        // Consume hourly quota (10 allowed, 11th returns 429)
        String token = null;
        for (int i = 0; i < 10; i++) {
            String resp = mockMvc.perform(get("/api/assessment/generate")
                            .param("domain", "Backend Systems")
                            .header("Authorization", "Bearer " + jwt))
                    .andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsString();
            if (i == 0) {
                token = objectMapper.readTree(resp).path("data").path("assessmentToken").asText();
            }
        }

        mockMvc.perform(get("/api/assessment/generate")
                        .param("domain", "Backend Systems")
                        .header("Authorization", "Bearer " + jwt))
                .andExpect(status().isTooManyRequests());

        String submitBody = objectMapper.writeValueAsString(java.util.Map.of(
                "domain", "Backend Systems",
                "assessmentToken", token,
                "answers", List.of(0, 1, 2, 3, 0, 1, 2, 3, 0, 1),
                "codingAnswers", List.of("public ListNode reverse(ListNode h) { return h; }", "")
        ));

        mockMvc.perform(post("/api/assessment/submit")
                        .header("Authorization", "Bearer " + jwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(submitBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.score").value(10))
                .andExpect(jsonPath("$.data.attemptId").isNumber())
                .andExpect(jsonPath("$.data.domain").value("Backend Systems"));

        mockMvc.perform(get("/api/assessment/history")
                        .header("Authorization", "Bearer " + jwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].score").value(10))
                .andExpect(jsonPath("$.data[0].domain").value("Backend Systems"));
    }

    private String buildValid10McqAssessmentJson() {
        StringBuilder mcqs = new StringBuilder("[");
        for (int i = 0; i < 10; i++) {
            if (i > 0) mcqs.append(",");
            String diff = i < 5 ? "easy" : "hard";
            mcqs.append(String.format(
                    "{\"question\":\"Question %d?\",\"options\":[\"Opt A\",\"Opt B\",\"Opt C\",\"Opt D\"],\"correctOptionIndex\":%d,\"difficulty\":\"%s\"}",
                    i + 1, i % 4, diff));
        }
        mcqs.append("]");
        return String.format(
                "{\"mcqs\":%s,\"coding\":[{\"title\":\"Task 1\",\"description\":\"Solve 1\"},{\"title\":\"Task 2\",\"description\":\"Solve 2\"}]}",
                mcqs);
    }
}
