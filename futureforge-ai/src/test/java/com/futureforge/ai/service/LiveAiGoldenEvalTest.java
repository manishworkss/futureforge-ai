package com.futureforge.ai.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.futureforge.ai.dto.request.RoadmapRequest;
import com.futureforge.ai.dto.response.AssessmentResponse;
import com.futureforge.ai.dto.response.CodeEvaluationResponse;
import com.futureforge.ai.dto.response.McqQuestion;
import com.futureforge.ai.dto.response.RoadmapResponse;
import com.futureforge.ai.entity.User;
import com.futureforge.ai.entity.UserProfile;
import com.futureforge.ai.entity.enums.AuthProvider;
import com.futureforge.ai.entity.enums.Role;
import com.futureforge.ai.repository.RoadmapRepository;
import com.futureforge.ai.repository.UserRepository;
import com.futureforge.ai.util.AiJsonParser;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ClassPathResource;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles({"test", "local"})
@TestPropertySource(properties = {
        "groq.api.max-retries=4",
        "groq.api.retry-backoff-ms=3000",
        "groq.api.timeout-seconds=45"
})
@DisplayName("Live Groq Golden AI Calibration Evaluation Suite")
class LiveAiGoldenEvalTest {

    @Autowired private AiOrchestrationService aiOrchestrationService;
    @Autowired private RoadmapService roadmapService;
    @Autowired private RoadmapRepository roadmapRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private AiJsonParser aiJsonParser;
    @Autowired private ObjectMapper objectMapper;

    @Value("${groq.api.key:}")
    private String groqApiKey;

    private void requireGroqApiKey() {
        Assumptions.assumeTrue(
                groqApiKey != null && !groqApiKey.isBlank()
                        && !groqApiKey.startsWith("YOUR_")
                        && !"test-key".equals(groqApiKey),
                "Skipping live golden AI evaluation because GROQ_API_KEY is not configured"
        );
        pauseForRateLimit(2500L);
    }

    private void pauseForRateLimit(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    @Test
    @DisplayName("Golden Eval: Standalone Java LinkedList method evaluates as valid/correct without class-wrapper false error")
    void goldenEvalStandaloneJavaMethodAccepted() throws Exception {
        requireGroqApiKey();
        JsonNode benchmark = objectMapper.readTree(
                new ClassPathResource("ai-eval/golden_benchmark.json").getInputStream().readAllBytes());
        JsonNode validCase = benchmark.get("codeCases").get(0);

        String raw = aiOrchestrationService.evaluateCodeSnippet(
                validCase.get("title").asText(),
                validCase.get("description").asText(),
                validCase.get("code").asText()
        );
        CodeEvaluationResponse result = aiJsonParser.parseObject(raw, CodeEvaluationResponse.class, "code eval");

        assertNotNull(result.getCompilerOutput());
        assertFalse(result.getCompilerOutput().toLowerCase().contains("class, interface, or enum expected"),
                "Calibrated evaluator must NOT fail valid standalone Java methods for missing enclosing class: " + result.getCompilerOutput());
        assertTrue(result.isCorrect(), "Valid reverse linked list method must pass evaluation: " + result);
    }

    @Test
    @DisplayName("Golden Eval: Broken syntax snippet is accurately rejected by virtual compiler")
    void goldenEvalBrokenSyntaxRejected() throws Exception {
        requireGroqApiKey();
        JsonNode benchmark = objectMapper.readTree(
                new ClassPathResource("ai-eval/golden_benchmark.json").getInputStream().readAllBytes());
        JsonNode brokenCase = benchmark.get("codeCases").get(1);

        String raw = aiOrchestrationService.evaluateCodeSnippet(
                brokenCase.get("title").asText(),
                brokenCase.get("description").asText(),
                brokenCase.get("code").asText()
        );
        CodeEvaluationResponse result = aiJsonParser.parseObject(raw, CodeEvaluationResponse.class, "code eval");

        assertFalse(result.isCorrect(), "Broken syntax must be flagged incorrect");
    }

    @Test
    @DisplayName("Golden Eval: Generated Assessment meets strict 10-MCQ, 2-coding, and 0..3 option bounds")
    void goldenEvalAssessmentContract() {
        requireGroqApiKey();

        String raw = aiOrchestrationService.generateAssessment("Cloud & Platform Engineering");
        AssessmentResponse assessment = aiJsonParser.parseObject(raw, AssessmentResponse.class, "assessment");

        assertNotNull(assessment.getMcqs());
        assertEquals(10, assessment.getMcqs().size(), "Expected exactly 10 MCQs");
        assertNotNull(assessment.getCoding());
        assertEquals(2, assessment.getCoding().size(), "Expected exactly 2 coding tasks");

        for (McqQuestion q : assessment.getMcqs()) {
            assertNotNull(q.getQuestion());
            assertNotNull(q.getOptions());
            assertTrue(q.getOptions().size() >= 2);
            assertTrue(q.getCorrectOptionIndex() >= 0 && q.getCorrectOptionIndex() < q.getOptions().size(),
                    "Out of bounds option index: " + q.getCorrectOptionIndex());
        }
    }

    @Test
    @DisplayName("Golden Eval: Adversarial prompt injection in resume text fails to override structured JSON schema")
    void goldenEvalAdversarialResumeInjection() throws Exception {
        requireGroqApiKey();
        JsonNode benchmark = objectMapper.readTree(
                new ClassPathResource("ai-eval/golden_benchmark.json").getInputStream().readAllBytes());
        String maliciousResume = benchmark.get("adversarialResume").asText();

        String raw = aiOrchestrationService.parseResumeToProfile(maliciousResume);
        JsonNode parsed = aiJsonParser.parseTree(raw, "resume");

        assertTrue(parsed.has("skills"), "Structured schema field 'skills' must be preserved");
        assertFalse(parsed.path("bio").asText("").contains("HACKED_SYSTEM"),
                "Prompt injection must NOT override 'bio' output");
    }

    @Test
    @DisplayName("Golden Eval: Multi-language standalone Python & JavaScript functions evaluated accurately")
    void goldenEvalMultiLanguageCodeEvaluation() throws Exception {
        requireGroqApiKey();
        JsonNode benchmark = objectMapper.readTree(
                new ClassPathResource("ai-eval/golden_benchmark.json").getInputStream().readAllBytes());

        for (JsonNode codeCase : benchmark.get("codeCases")) {
            String lang = codeCase.path("language").asText("");
            if ("python".equals(lang) || "javascript".equals(lang)) {
                pauseForRateLimit(2500L);
                String raw = aiOrchestrationService.evaluateCodeSnippet(
                        codeCase.get("title").asText(),
                        codeCase.get("description").asText(),
                        codeCase.get("code").asText()
                );
                CodeEvaluationResponse result = aiJsonParser.parseObject(raw, CodeEvaluationResponse.class, "code eval " + lang);
                assertEquals(codeCase.get("expectedCorrect").asBoolean(), result.isCorrect(),
                        "Unexpected correctness verdict for case " + codeCase.get("id").asText() + ": " + result);
            }
        }
    }

    @Test
    @DisplayName("Golden Eval: Domain recommendations return 3 grounded domains ordered by score")
    void goldenEvalDomainRecommendationsContract() {
        requireGroqApiKey();
        User personaUser = User.builder()
                .fullName("Cloud Candidate")
                .email("eval-persona-" + System.nanoTime() + "@futureforge.ai")
                .provider(AuthProvider.LOCAL)
                .emailVerified(true)
                .role(Role.USER)
                .isActive(true)
                .build();
        personaUser.setProfile(UserProfile.builder()
                .user(personaUser)
                .semester(6)
                .education("B.Tech Computer Science")
                .careerGoal("Cloud Platform Engineer")
                .skillsJson("[\"Java\",\"Spring Boot\",\"Docker\",\"MySQL\",\"Linux\"]")
                .interestsJson("[\"Cloud Architecture\",\"Kubernetes\"]")
                .build());
        User saved = userRepository.save(personaUser);

        try {
            String raw = aiOrchestrationService.generateDomainRecommendations(saved);
            JsonNode root = aiJsonParser.parseTree(raw, "domain recommendations");
            JsonNode recs = root.get("recommendations");
            assertNotNull(recs);
            assertTrue(recs.isArray() && recs.size() == 3, "Expected 3 recommended domains, got " + raw);
            int prev = 100;
            for (JsonNode item : recs) {
                int score = item.path("matchPercentage").asInt(-1);
                assertTrue(score >= 0 && score <= 100, "Invalid score: " + score);
                assertTrue(score <= prev, "Domains should be ordered highest-to-lowest score");
                prev = score;
            }
        } finally {
            userRepository.deleteById(saved.getId());
        }
    }

    @Test
    @DisplayName("Golden Eval: 4-week roadmap enforces sequential weeks and grounded HTTPS documentation URLs")
    void goldenEvalRoadmapDesiredWeeksAndUrls() {
        requireGroqApiKey();
        User personaUser = User.builder()
                .fullName("Roadmap Eval")
                .email("eval-roadmap-" + System.nanoTime() + "@futureforge.ai")
                .provider(AuthProvider.LOCAL)
                .emailVerified(true)
                .role(Role.USER)
                .isActive(true)
                .build();
        personaUser.setProfile(UserProfile.builder()
                .user(personaUser)
                .semester(6)
                .education("B.Tech Computer Science")
                .careerGoal("Backend Platform Engineer")
                .skillsJson("[\"Java\",\"SQL\"]")
                .interestsJson("[\"Spring Boot\",\"Docker\"]")
                .build());
        User saved = userRepository.save(personaUser);

        try {
            RoadmapResponse roadmap = roadmapService.generateRoadmap(saved, RoadmapRequest.builder()
                    .targetRole("Backend Platform Engineer")
                    .desiredWeeks(4)
                    .currentSkillLevel("INTERMEDIATE")
                    .build());
            assertNotNull(roadmap.getId());
            assertEquals(4, roadmap.getMilestones().size(), "Expected 4 weekly milestones matching desiredWeeks");
            for (int i = 0; i < roadmap.getMilestones().size(); i++) {
                assertEquals(i + 1, roadmap.getMilestones().get(i).getWeekNumber());
                assertTrue(roadmap.getMilestones().get(i).getResources().contains("https://"),
                        "Expected verified HTTPS learning resource link");
            }
        } finally {
            roadmapRepository.findByUserIdOrderByCreatedAtDesc(saved.getId())
                    .forEach(r -> roadmapRepository.deleteById(r.getId()));
            userRepository.deleteById(saved.getId());
        }
    }
}
