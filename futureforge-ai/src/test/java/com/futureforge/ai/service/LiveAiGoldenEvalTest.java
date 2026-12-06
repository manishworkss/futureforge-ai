package com.futureforge.ai.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.futureforge.ai.dto.response.AssessmentResponse;
import com.futureforge.ai.dto.response.CodeEvaluationResponse;
import com.futureforge.ai.dto.response.McqQuestion;
import com.futureforge.ai.util.AiJsonParser;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ClassPathResource;
import org.springframework.test.context.ActiveProfiles;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles({"test", "local"})
@DisplayName("Live Groq Golden AI Calibration Evaluation Suite")
class LiveAiGoldenEvalTest {

    @Autowired private AiOrchestrationService aiOrchestrationService;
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
}
