package com.futureforge.ai.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.futureforge.ai.entity.User;
import com.futureforge.ai.exception.UpstreamServiceException;
import com.futureforge.ai.util.AiJsonParser;
import com.futureforge.ai.util.JourneySecurityUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

/**
 * AI generation layer for the complete Student Learning Journey.
 * Delegates all LLM calls to GroqAiService with strict JSON schemas,
 * anti-duplication prompts, and URL sanitization — zero hardcoded student results.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class JourneyAiService {

    private final GroqAiService groqAiService;
    private final ProfileService profileService;
    private final CuratedCurriculumCatalog curriculumCatalog;
    private final AiJsonParser aiJsonParser;
    private final ObjectMapper objectMapper;

    public ArrayNode generateInitialAssessmentQuestions(User user) {
        String profileContext = safe(profileService.buildProfileContext(user), 3000);
        String systemPrompt = """
                You are 'FutureForge AI Mentor', an expert technical and non-technical assessor.
                Analyze the student's profile and generate a personalized 30-mark baseline diagnostic assessment.
                Include EXACTLY 15 multiple-choice questions worth 2 marks each (Total = 30 marks):
                - 5 questions with level "BEGINNER" (10 marks total)
                - 5 questions with level "INTERMEDIATE" (10 marks total)
                - 5 questions with level "ADVANCED" (10 marks total)

                Mix conceptual, logical reasoning, practical scenario, problem-solving, domain-specific, and application-based questions.
                Every question MUST be tailored directly to the student's declared education, skills, interests, and career goal.
                Each question must have EXACTLY 4 distinct options and a valid 0-based correctIndex (0-3).

                Return valid JSON ONLY (no markdown fences):
                {
                  "questions": [
                    {
                      "id": 1,
                      "level": "BEGINNER",
                      "category": "Conceptual",
                      "topic": "Core Fundamentals",
                      "marks": 2,
                      "question": "...",
                      "options": ["A", "B", "C", "D"],
                      "correctIndex": 0,
                      "explanation": "Concise explanation of the right answer"
                    }
                  ]
                }
                """;
        String userPrompt = "## Student Profile:\n" + profileContext + "\nGenerate the 15-question (30-mark) baseline assessment.";
        JsonNode root = parseJsonWithRetry(systemPrompt, userPrompt, "initial assessment");
        ArrayNode arr = asQuestionsArray(root, 15);
        int idx = 1;
        for (JsonNode n : arr) {
            if (n instanceof ObjectNode obj) {
                obj.put("id", idx++);
                obj.put("marks", 2);
                normalizeOptionBounds(obj);
            }
        }
        return arr;
    }

    public ObjectNode analyzeInitialAssessment(
            User user,
            int totalScore,
            int beginnerScore,
            int intermediateScore,
            int advancedScore,
            String assignedLevel,
            List<String> missedTopics,
            List<String> strongTopics
    ) {
        String profileContext = safe(profileService.buildProfileContext(user), 2500);
        String systemPrompt = """
                You are 'FutureForge AI Mentor', an analytical career evaluator.
                Based STRICTLY on the student's real profile and baseline assessment results below, produce an honest diagnostic analysis.
                Do NOT invent scores or skills not supported by the data.

                Return valid JSON ONLY:
                {
                  "summary": "2-3 sentence honest summary",
                  "strongAreas": ["..."],
                  "weakAreas": ["..."],
                  "skillGaps": ["..."],
                  "recommendedLearningAreas": ["..."],
                  "careerSuitability": "Clear statement of current readiness and best-fit directions"
                }
                """;
        String userPrompt = String.format(
                "Profile:\n%s\n\nScores: Total %d/30 (Beginner %d/10, Intermediate %d/10, Advanced %d/10)\nAssigned Level: %s\nStrong Topics: %s\nMissed Topics: %s",
                profileContext, totalScore, beginnerScore, intermediateScore, advancedScore, assignedLevel,
                String.join(", ", strongTopics), String.join(", ", missedTopics)
        );
        JsonNode root = parseJsonWithRetry(systemPrompt, userPrompt, "initial assessment analysis");
        return root instanceof ObjectNode obj ? obj : objectMapper.createObjectNode();
    }

    public ArrayNode recommendDomains(User user, String assessmentSummary) {
        String profileContext = safe(profileService.buildProfileContext(user), 3000);
        String taxonomy = curriculumCatalog.getTaxonomySummary();
        String systemPrompt = """
                You are 'FutureForge AI Mentor', a Career Strategist supporting BOTH technical and non-technical domains.
                Recommend EXACTLY 4 personalized career domains tailored to the student's profile and baseline assessment performance.
                Do NOT fabricate skills they do not have.

                Reference Track Taxonomy:
                """ + taxonomy + """

                Return valid JSON ONLY:
                {
                  "recommendations": [
                    {
                      "domainName": "...",
                      "description": "Concise domain description",
                      "compatibilityScore": 82,
                      "compatibilityExplanation": "Why this score fits their real skills and test results",
                      "requiredSkills": ["..."],
                      "matchingSkills": ["..."],
                      "missingSkills": ["..."],
                      "careerOpportunities": ["Role 1", "Role 2"],
                      "estimatedDuration": "12-16 weeks",
                      "recommendedStartLevel": "BEGINNER|INTERMEDIATE|ADVANCED",
                      "reason": "Specific reason grounded in their profile"
                    }
                  ]
                }
                """;
        String userPrompt = "Profile:\n" + profileContext + "\n\nAssessment Summary:\n" + safe(assessmentSummary, 1500);
        JsonNode root = parseJsonWithRetry(systemPrompt, userPrompt, "journey domain recommendations");
        JsonNode recs = root.get("recommendations");
        if (recs == null || !recs.isArray() || recs.isEmpty()) {
            throw new UpstreamServiceException("AI returned no domain recommendations. Please retry.");
        }
        return (ArrayNode) recs;
    }

    public ObjectNode analyzeCustomDomain(User user, String customDomain, String assessmentSummary) {
        String profileContext = safe(profileService.buildProfileContext(user), 2500);
        String systemPrompt = """
                You are 'FutureForge AI Mentor'. A student chose a custom career domain (technical or non-technical).
                Analyze their readiness, prerequisite gaps, required skills, and realistic learning duration.

                Return valid JSON ONLY:
                {
                  "domainName": "...",
                  "description": "...",
                  "compatibilityScore": 65,
                  "compatibilityExplanation": "...",
                  "requiredSkills": ["..."],
                  "matchingSkills": ["..."],
                  "missingSkills": ["..."],
                  "careerOpportunities": ["..."],
                  "estimatedDuration": "12-16 weeks",
                  "recommendedStartLevel": "BEGINNER|INTERMEDIATE|ADVANCED",
                  "reason": "..."
                }
                """;
        String userPrompt = "Custom Domain: " + safe(customDomain, 200)
                + "\n\nProfile:\n" + profileContext
                + "\n\nAssessment Summary:\n" + safe(assessmentSummary, 1500);
        JsonNode root = parseJsonWithRetry(systemPrompt, userPrompt, "custom domain analysis");
        if (!(root instanceof ObjectNode obj)) {
            throw new UpstreamServiceException("AI returned invalid custom domain analysis.");
        }
        obj.put("domainName", customDomain.trim());
        return obj;
    }

    public ObjectNode generatePersonalizedRoadmap(
            User user,
            String domainName,
            String currentLevel,
            String assessmentSummary,
            String missingSkills
    ) {
        String profileContext = safe(profileService.buildProfileContext(user), 2500);
        String systemPrompt = """
                You are 'FutureForge AI Mentor', a Principal Curriculum Architect.
                Generate a personalized, sequential 4-to-5 step mastery roadmap tailored to THIS student's level and gaps.
                Supports both technical and non-technical domains.
                CRITICAL: Only include real, well-known, publicly accessible official documentation/YouTube search/article URLs.
                Never invent fake URLs, localhost links, or example.com links. Prefer official docs (e.g. https://dev.java/learn/, https://spring.io/guides, https://react.dev/learn, https://docs.python.org/3/, https://developer.mozilla.org/, https://www.youtube.com/results?search_query=...).

                Return valid JSON ONLY:
                {
                  "targetLevel": "JOB_READY",
                  "estimatedDuration": "12 weeks",
                  "skillsToAcquire": ["..."],
                  "finalObjectives": ["..."],
                  "steps": [
                    {
                      "stepNumber": 1,
                      "title": "...",
                      "objective": "...",
                      "prerequisites": "...",
                      "expectedOutcomes": "...",
                      "estimatedTime": "2 weeks",
                      "learningContent": {
                        "coreConcepts": ["..."],
                        "topicBreakdown": ["..."],
                        "fundamentals": "...",
                        "advancedNotes": "...",
                        "realWorldExamples": ["..."],
                        "practicalUseCases": ["..."],
                        "commonMistakes": ["..."],
                        "industryApplications": ["..."]
                      },
                      "practice": {
                        "practiceQuestions": ["..."],
                        "conceptualExercises": ["..."],
                        "practicalAssignments": ["..."],
                        "problemStatement": "...",
                        "miniProject": "...",
                        "codingChallenge": "..."
                      },
                      "resources": [
                        {
                          "title": "Official Docs",
                          "url": "https://...",
                          "type": "DOCS|YOUTUBE|ARTICLE|TUTORIAL|GITHUB"
                        }
                      ]
                    }
                  ]
                }
                """;
        String userPrompt = String.format(
                "Target Domain: %s\nCurrent Level: %s\nMissing Skills: %s\nAssessment Summary: %s\nProfile:\n%s",
                safe(domainName, 160), safe(currentLevel, 30), safe(missingSkills, 800),
                safe(assessmentSummary, 1200), profileContext
        );
        JsonNode root = parseJsonWithRetry(systemPrompt, userPrompt, "personalized roadmap");
        if (!(root instanceof ObjectNode obj) || !obj.has("steps") || !obj.get("steps").isArray() || obj.get("steps").isEmpty()) {
            throw new UpstreamServiceException("AI returned a roadmap without steps. Please retry.");
        }
        // Sanitize every external resource URL so fake/invalid links are stripped
        for (JsonNode stepNode : obj.get("steps")) {
            if (stepNode instanceof ObjectNode sObj && sObj.has("resources") && sObj.get("resources").isArray()) {
                ArrayNode clean = objectMapper.createArrayNode();
                for (JsonNode r : sObj.get("resources")) {
                    String safeUrl = JourneySecurityUtils.sanitizeResourceUrl(r.path("url").asText(""));
                    if (safeUrl != null) {
                        ObjectNode ro = objectMapper.createObjectNode();
                        ro.put("title", r.path("title").asText("Reference Resource"));
                        ro.put("url", safeUrl);
                        ro.put("type", r.path("type").asText("ARTICLE"));
                        ro.put("validated", true);
                        clean.add(ro);
                    }
                }
                if (clean.isEmpty()) {
                    ObjectNode ytFallback = objectMapper.createObjectNode();
                    String q = java.net.URLEncoder.encode(
                            domainName + " " + sObj.path("title").asText(""), java.nio.charset.StandardCharsets.UTF_8);
                    ytFallback.put("title", "YouTube Tutorials: " + sObj.path("title").asText(""));
                    ytFallback.put("url", "https://www.youtube.com/results?search_query=" + q);
                    ytFallback.put("type", "YOUTUBE");
                    ytFallback.put("validated", true);
                    clean.add(ytFallback);
                }
                sObj.set("resources", clean);
            }
        }
        return obj;
    }

    public ArrayNode generateUniqueAssessmentQuestions(
            String contextTitle,
            String domainName,
            String difficultyLevel,
            String scopeDescription,
            int count,
            List<String> previousQuestionTexts
    ) {
        String avoidList = previousQuestionTexts.stream()
                .limit(40)
                .map(q -> "- " + q.replace("\n", " "))
                .collect(Collectors.joining("\n"));

        String systemPrompt = """
                You are 'FutureForge AI Mentor', a strict assessment generator.
                Generate EXACTLY %d BRAND-NEW, practical, scenario-based multiple-choice questions.
                Difficulty Level: %s.
                Domain: %s.
                Focus strictly on: %s.
                CRITICAL: Do NOT repeat, paraphrase, or superficially reword ANY previously asked question listed below.
                Each question must have EXACTLY 4 distinct options and a 0-based correctIndex (0-3).

                Return valid JSON ONLY:
                {
                  "questions": [
                    {
                      "id": 1,
                      "level": "%s",
                      "topic": "...",
                      "question": "...",
                      "options": ["A", "B", "C", "D"],
                      "correctIndex": 0,
                      "explanation": "..."
                    }
                  ]
                }
                """.formatted(count, difficultyLevel, domainName, scopeDescription, difficultyLevel);

        String userPrompt = "Assessment: " + contextTitle
                + (avoidList.isBlank() ? "" : "\n\nPreviously asked questions (NEVER repeat or reword):\n" + avoidList);

        ArrayNode accepted = objectMapper.createArrayNode();
        List<String> seen = new java.util.ArrayList<>(previousQuestionTexts);

        for (int round = 0; round < 2 && accepted.size() < count; round++) {
            JsonNode root = parseJsonWithRetry(systemPrompt, userPrompt, "dynamic mastery assessment");
            JsonNode qs = root.get("questions");
            if (qs == null || !qs.isArray()) continue;
            for (JsonNode qNode : qs) {
                if (accepted.size() >= count) break;
                if (!(qNode instanceof ObjectNode obj)) continue;
                String qText = obj.path("question").asText("");
                if (JourneySecurityUtils.isDuplicateQuestion(qText, seen, 0.72)) {
                    continue;
                }
                normalizeOptionBounds(obj);
                obj.put("id", accepted.size() + 1);
                accepted.add(obj);
                seen.add(qText);
            }
        }

        if (accepted.isEmpty()) {
            throw new UpstreamServiceException("Failed to generate unique assessment questions. Please retry.");
        }
        return accepted;
    }

    public ObjectNode generateStepFeedback(
            String stepTitle,
            int scorePct,
            boolean passed,
            int passThreshold,
            List<String> weakTopics
    ) {
        String systemPrompt = """
                You are 'FutureForge AI Mentor'. Provide concise, honest, actionable feedback for a milestone assessment.
                Return valid JSON ONLY:
                {
                  "feedback": "2-3 sentence targeted feedback",
                  "revisionRecommendations": ["Actionable topic/step to revise"]
                }
                """;
        String userPrompt = String.format(
                "Milestone: %s\nScore: %d%%\nRequired Threshold: %d%%\nPassed: %s\nWeak Topics: %s",
                stepTitle, scorePct, passThreshold, passed, String.join(", ", weakTopics)
        );
        try {
            JsonNode root = parseJsonWithRetry(systemPrompt, userPrompt, "step feedback");
            if (root instanceof ObjectNode obj) return obj;
        } catch (Exception e) {
            log.warn("Step feedback fallback used: {}", e.getMessage());
        }
        ObjectNode fallback = objectMapper.createObjectNode();
        fallback.put("feedback", passed
                ? "Mastery verified at " + scorePct + "%. You unlocked the next milestone."
                : "Scored " + scorePct + "% (need " + passThreshold + "%). Review weak concepts and re-attempt with fresh questions.");
        ArrayNode recs = objectMapper.createArrayNode();
        for (String wt : weakTopics) recs.add("Re-study: " + wt);
        fallback.set("revisionRecommendations", recs);
        return fallback;
    }

    public String generateSkillReportNarrative(String factsJson) {
        String systemPrompt = """
                You are 'FutureForge AI Mentor'. Write a concise, factual executive summary and job-readiness evaluation
                grounded STRICTLY in the real performance JSON provided. NEVER invent skills, scores, or projects.
                Return valid JSON ONLY:
                {
                  "professionalSummary": "3-4 sentence professional summary",
                  "jobReadinessEvaluation": "Clear honest readiness assessment",
                  "recommendedJobRoles": ["Role 1", "Role 2", "Role 3"],
                  "remainingWeaknesses": ["..."]
                }
                """;
        try {
            JsonNode root = parseJsonWithRetry(systemPrompt, factsJson, "skill report narrative");
            return objectMapper.writeValueAsString(root);
        } catch (Exception e) {
            throw new UpstreamServiceException("Failed to synthesize AI skill report narrative", e);
        }
    }

    private JsonNode parseJsonWithRetry(String systemPrompt, String userPrompt, String label) {
        UpstreamServiceException last = null;
        for (int attempt = 1; attempt <= 2; attempt++) {
            try {
                String raw = groqAiService.chatAsJson(systemPrompt, userPrompt);
                return aiJsonParser.parseTree(raw, label);
            } catch (UpstreamServiceException ex) {
                last = ex;
                log.warn("AI generation ({}) attempt {} failed: {}", label, attempt, ex.getMessage());
            }
        }
        throw last != null ? last : new UpstreamServiceException("AI failed to generate " + label);
    }

    private ArrayNode asQuestionsArray(JsonNode root, int minExpected) {
        JsonNode q = root.get("questions");
        if (q == null || !q.isArray() || q.isEmpty()) {
            throw new UpstreamServiceException("AI returned empty questions array.");
        }
        if (q.size() < Math.min(5, minExpected)) {
            throw new UpstreamServiceException("AI returned too few questions (" + q.size() + ").");
        }
        return (ArrayNode) q;
    }

    private void normalizeOptionBounds(ObjectNode qObj) {
        JsonNode opts = qObj.get("options");
        if (opts == null || !opts.isArray() || opts.size() < 2) {
            ArrayNode fallbackOpts = objectMapper.createArrayNode();
            fallbackOpts.add("Option A").add("Option B").add("Option C").add("Option D");
            qObj.set("options", fallbackOpts);
            qObj.put("correctIndex", 0);
            return;
        }
        int ci = qObj.path("correctIndex").asInt(0);
        if (ci < 0 || ci >= opts.size()) {
            qObj.put("correctIndex", 0);
        }
    }

    private String safe(String s, int max) {
        if (s == null) return "";
        return s.length() <= max ? s : s.substring(0, max);
    }
}
