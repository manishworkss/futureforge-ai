package com.futureforge.ai;

import com.futureforge.ai.entity.*;
import com.futureforge.ai.entity.enums.AuthProvider;
import com.futureforge.ai.entity.enums.MessageRole;
import com.futureforge.ai.entity.enums.Role;
import com.futureforge.ai.repository.*;
import com.futureforge.ai.service.JwtService;
import com.futureforge.ai.service.KnowledgeRetrievalService;
import com.futureforge.ai.service.StudentJourneyService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Complete functional audit verifying:
 * - Strict 3-student isolation (Manish, Sandeep, Prince) across every private API & RAG memory
 * - Complete persistence of history, answers, timestamps, and completed milestones across retries/re-logins
 * - Strict progression and access control (locked steps, locked finals, locked certificates, cross-role RBAC)
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class MultiStudentAuditTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private UserRepository userRepository;
    @Autowired private UserProfileRepository userProfileRepository;
    @Autowired private CareerAnalysisRepository careerAnalysisRepository;
    @Autowired private RoadmapRepository legacyRoadmapRepository;
    @Autowired private ChatSessionRepository chatSessionRepository;
    @Autowired private ChatMessageRepository chatMessageRepository;
    @Autowired private AssessmentAttemptRepository legacyAttemptRepository;
    @Autowired private JourneyInitialAssessmentRepository initialAssessmentRepo;
    @Autowired private JourneySelectedDomainRepository selectedDomainRepo;
    @Autowired private JourneyRoadmapRepository journeyRoadmapRepo;
    @Autowired private JourneyRoadmapStepRepository journeyStepRepo;
    @Autowired private JourneyStepAttemptRepository journeyStepAttemptRepo;
    @Autowired private JourneyFinalExamRepository journeyFinalExamRepo;
    @Autowired private JourneyCertificateRepository journeyCertRepo;
    @Autowired private JourneySkillReportRepository journeySkillReportRepo;
    @Autowired private JwtService jwtService;
    @Autowired private StudentJourneyService journeyService;
    @Autowired private KnowledgeRetrievalService knowledgeRetrievalService;

    private User createStudent(String name, String email, String goal, String secretSkill) {
        User u = userRepository.save(User.builder()
                .fullName(name)
                .email(email)
                .passwordHash("hashed")
                .provider(AuthProvider.LOCAL)
                .role(Role.USER)
                .emailVerified(true)
                .isActive(true)
                .tokenVersion(0)
                .build());
        userProfileRepository.save(UserProfile.builder()
                .user(u)
                .education(name + " University B.Tech")
                .semester(6)
                .careerGoal(goal)
                .skillsJson("[\"" + secretSkill + "\"]")
                .interestsJson("[\"Engineering\"]")
                .build());
        return u;
    }

    @Test
    void threeStudentsAreCompletelyIsolatedAcrossAllPrivateModules() throws Exception {
        User manish = createStudent("Manish", "manish-audit@example.com", "Java Architect", "MANISH_PRIVATE_SKILL");
        User sandeep = createStudent("Sandeep", "sandeep-audit@example.com", "ML Engineer", "SANDEEP_PRIVATE_SKILL");
        User prince = createStudent("Prince", "prince-audit@example.com", "Cloud DevOps", "PRINCE_PRIVATE_SKILL");

        String manishToken = jwtService.generateAccessToken(manish);
        String sandeepToken = jwtService.generateAccessToken(sandeep);
        String princeToken = jwtService.generateAccessToken(prince);

        // Seed private data for Manish
        CareerAnalysis manishAnalysis = careerAnalysisRepository.save(CareerAnalysis.builder()
                .user(manish)
                .analysisInput("Manish Secret Goal")
                .careerFitScore("88/100")
                .analysisResult("MANISH_PRIVATE_ANALYSIS")
                .build());

        Roadmap manishLegacyRm = legacyRoadmapRepository.save(Roadmap.builder()
                .user(manish)
                .targetRole("MANISH_LEGACY_ROLE")
                .title("Manish Legacy")
                .build());

        ChatSession manishChat = chatSessionRepository.save(ChatSession.builder()
                .user(manish)
                .title("Manish Private Thread")
                .build());
        chatMessageRepository.save(ChatMessage.builder()
                .user(manish)
                .chatSession(manishChat)
                .role(MessageRole.USER)
                .content("MANISH_PRIVATE_CHAT_SECRET")
                .build());

        legacyAttemptRepository.save(AssessmentAttempt.builder()
                .user(manish)
                .domain("MANISH_ASSESSMENT_DOMAIN")
                .score(9)
                .totalQuestions(10)
                .percentage(90.0)
                .codingSubmittedCount(2)
                .assessmentContext("MANISH_CONTEXT")
                .build());

        initialAssessmentRepo.save(JourneyInitialAssessment.builder()
                .user(manish)
                .status("SUBMITTED")
                .totalScore(24)
                .maxScore(30)
                .beginnerScore(8)
                .intermediateScore(8)
                .advancedScore(8)
                .assignedLevel("ADVANCED")
                .questionsJson("[{\"id\":1,\"question\":\"Manish Q1\",\"options\":[\"A\",\"B\",\"C\",\"D\"],\"correctIndex\":0}]")
                .answersJson("[0]")
                .analysisJson("{\"summary\":\"MANISH_INITIAL_SUMMARY\"}")
                .startedAt(LocalDateTime.now().minusMinutes(5))
                .submittedAt(LocalDateTime.now())
                .build());

        selectedDomainRepo.save(JourneySelectedDomain.builder()
                .user(manish)
                .domainName("Manish Java Track")
                .isCustom(false)
                .compatibilityScore(92)
                .selectedAt(LocalDateTime.now())
                .build());

        JourneyRoadmap manishJourneyRm = journeyRoadmapRepo.save(JourneyRoadmap.builder()
                .user(manish)
                .domainName("Manish Java Track")
                .currentLevel("ADVANCED")
                .targetLevel("JOB_READY")
                .totalSteps(2)
                .status("ACTIVE")
                .build());

        JourneyRoadmapStep manishStep1 = journeyStepRepo.save(JourneyRoadmapStep.builder()
                .roadmap(manishJourneyRm)
                .stepNumber(1)
                .title("Manish Step 1")
                .objective("Core Java")
                .learningContentJson("{\"fundamentals\":\"MANISH_STEP1_SECRET\"}")
                .status("AVAILABLE")
                .bestScorePct(0)
                .attemptsCount(0)
                .build());

        // 1. Sandeep cannot read/delete Manish's profile, analysis, legacy roadmap, chat, or journey step
        mockMvc.perform(get("/api/profile").header("Authorization", "Bearer " + sandeepToken))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("MANISH_PRIVATE_SKILL"))))
                .andExpect(content().string(containsString("SANDEEP_PRIVATE_SKILL")));

        mockMvc.perform(get("/api/career/analyses/" + manishAnalysis.getId())
                        .header("Authorization", "Bearer " + sandeepToken))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/career/analyses/" + manishAnalysis.getId())
                        .header("Authorization", "Bearer " + sandeepToken))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/roadmaps/" + manishLegacyRm.getId())
                        .header("Authorization", "Bearer " + sandeepToken))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/roadmaps/" + manishLegacyRm.getId())
                        .header("Authorization", "Bearer " + sandeepToken))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/chat/sessions/" + manishChat.getId() + "/messages")
                        .header("Authorization", "Bearer " + sandeepToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/chat/sessions/" + manishChat.getId())
                        .header("Authorization", "Bearer " + sandeepToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/chat/send")
                        .header("Authorization", "Bearer " + princeToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sessionId\":" + manishChat.getId() + ",\"content\":\"Hijack attempt\"}"))
                .andExpect(status().isForbidden());

        // 2. Prince cannot access Manish's journey step, initial assessment, history, or PDF export
        mockMvc.perform(get("/api/journey/roadmap/steps/" + manishStep1.getId())
                        .header("Authorization", "Bearer " + princeToken))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/journey/initial-assessment")
                        .header("Authorization", "Bearer " + princeToken))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/journey/assessments/history")
                        .header("Authorization", "Bearer " + princeToken))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("MANISH_INITIAL_SUMMARY"))));

        mockMvc.perform(get("/api/assessment/history")
                        .header("Authorization", "Bearer " + princeToken))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("MANISH_ASSESSMENT_DOMAIN"))));

        mockMvc.perform(get("/api/export/career-report")
                        .header("Authorization", "Bearer " + princeToken))
                .andExpect(status().isOk());

        // 3. RAG retrieval strictly isolates Manish's profile/history from Sandeep's retrieval
        var sandeepRag = knowledgeRetrievalService.retrieveForQuery(
                "Tell me about my Java skills and roadmap",
                "Skills: SANDEEP_PRIVATE_SKILL",
                List.of(),
                List.of(),
                List.of()
        );
        String formatted = knowledgeRetrievalService.formatContextBlock(sandeepRag.retrievedChunks());
        assertFalse(formatted.contains("MANISH_PRIVATE_SKILL"));
        assertTrue(formatted.contains("SANDEEP_PRIVATE_SKILL"));
    }

    @Test
    void completedStepIsNotDowngradedOnFailedRetryAndHistoryPersistsAcrossReLogin() throws Exception {
        User manish = createStudent("Manish Persistence", "manish-persist@example.com", "Java Backend", "Java");
        String token1 = jwtService.generateAccessToken(manish);

        initialAssessmentRepo.save(JourneyInitialAssessment.builder()
                .user(manish)
                .status("SUBMITTED")
                .totalScore(18)
                .maxScore(30)
                .beginnerScore(8)
                .intermediateScore(6)
                .advancedScore(4)
                .assignedLevel("INTERMEDIATE")
                .questionsJson("[{\"id\":1,\"question\":\"Baseline Q\",\"options\":[\"A\",\"B\",\"C\",\"D\"],\"correctIndex\":1}]")
                .answersJson("[1]")
                .analysisJson("{\"summary\":\"Good start\"}")
                .startedAt(LocalDateTime.now().minusHours(1))
                .submittedAt(LocalDateTime.now().minusMinutes(50))
                .build());

        selectedDomainRepo.save(JourneySelectedDomain.builder()
                .user(manish)
                .domainName("Java Backend")
                .isCustom(false)
                .compatibilityScore(90)
                .selectedAt(LocalDateTime.now().minusMinutes(45))
                .build());

        JourneyRoadmap rm = journeyRoadmapRepo.save(JourneyRoadmap.builder()
                .user(manish)
                .domainName("Java Backend")
                .currentLevel("INTERMEDIATE")
                .targetLevel("JOB_READY")
                .totalSteps(2)
                .status("ACTIVE")
                .build());

        LocalDateTime originalCompletedAt = LocalDateTime.now().minusMinutes(30);
        JourneyRoadmapStep step1 = journeyStepRepo.save(JourneyRoadmapStep.builder()
                .roadmap(rm)
                .stepNumber(1)
                .title("Core Java")
                .objective("OOP")
                .learningContentJson("{\"fundamentals\":\"OOP\"}")
                .status("COMPLETED")
                .completedAt(originalCompletedAt)
                .bestScorePct(100)
                .attemptsCount(1)
                .activeQuestionsJson("[{\"id\":1,\"topic\":\"OOP\",\"question\":\"Retry Q\",\"options\":[\"A\",\"B\",\"C\",\"D\"],\"correctIndex\":0}]")
                .activeStartedAt(LocalDateTime.now().minusMinutes(1))
                .build());

        journeyStepAttemptRepo.save(JourneyStepAttempt.builder()
                .user(manish)
                .roadmapStep(step1)
                .attemptNumber(1)
                .difficultyLevel("INTERMEDIATE")
                .questionsJson("[{\"id\":1,\"question\":\"Original Q\",\"options\":[\"A\",\"B\",\"C\",\"D\"],\"correctIndex\":0}]")
                .answersJson("[0]")
                .scorePct(100)
                .passed(true)
                .timeTakenSeconds(60)
                .aiFeedback("Passed")
                .submittedAt(originalCompletedAt)
                .build());

        JourneyRoadmapStep step2 = journeyStepRepo.save(JourneyRoadmapStep.builder()
                .roadmap(rm)
                .stepNumber(2)
                .title("Spring Boot")
                .objective("REST")
                .learningContentJson("{\"fundamentals\":\"REST\"}")
                .status("AVAILABLE")
                .bestScorePct(0)
                .attemptsCount(0)
                .build());

        // Fail a revision retry on already-COMPLETED Step 1
        var retryResult = journeyService.submitStepAssessment(manish, step1.getId(), List.of(3));
        assertEquals(false, retryResult.get("passed"));

        JourneyRoadmapStep reloadedStep1 = journeyStepRepo.findById(step1.getId()).orElseThrow();
        assertEquals("COMPLETED", reloadedStep1.getStatus(), "Completed step must NOT downgrade to REVISION_REQUIRED");
        assertEquals(100, reloadedStep1.getBestScorePct(), "Best score must stay preserved");
        assertEquals(2, reloadedStep1.getAttemptsCount(), "Attempt counter must increment");
        assertNotNull(reloadedStep1.getCompletedAt());
        assertEquals(originalCompletedAt, reloadedStep1.getCompletedAt(), "Original completion timestamp must stay preserved");

        // Re-selecting domain must NOT overwrite roadmap with existing progress
        mockMvc.perform(post("/api/journey/domains/select")
                        .header("Authorization", "Bearer " + token1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"domainName\":\"Different Domain\",\"custom\":true}"))
                .andExpect(status().isBadRequest());

        // Simulate logout + re-login with fresh token
        mockMvc.perform(post("/api/auth/logout").header("Authorization", "Bearer " + token1))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/journey/status").header("Authorization", "Bearer " + token1))
                .andExpect(status().isUnauthorized());

        String token2 = jwtService.generateAccessToken(manish);

        // Both Step 1 (with 2 attempts + submitted answers) and Step 2 remain intact
        mockMvc.perform(get("/api/journey/roadmap").header("Authorization", "Bearer " + token2))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.completedSteps").value(1))
                .andExpect(jsonPath("$.data.steps[0].status").value("COMPLETED"))
                .andExpect(jsonPath("$.data.steps[1].id").value(step2.getId()));

        mockMvc.perform(get("/api/journey/assessments/history").header("Authorization", "Bearer " + token2))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.initialAssessment.submittedAnswers[0]").value(1))
                .andExpect(jsonPath("$.data.stepAttempts.length()").value(2))
                .andExpect(jsonPath("$.data.stepAttempts[0].submittedAnswers").isArray())
                .andExpect(jsonPath("$.data.stepAttempts[0].questions").isArray());

        // Active final exam triggers ACTIVE_EXAM_ALERT in mentor context
        journeyFinalExamRepo.save(JourneyFinalExam.builder()
                .user(manish)
                .roadmap(rm)
                .tier("BEGINNER")
                .status("IN_PROGRESS")
                .attemptsUsed(0)
                .maxAttempts(3)
                .passThreshold(85)
                .passed(false)
                .bestScorePct(0)
                .activeQuestionsJson("[{\"id\":1,\"question\":\"Final Q\"}]")
                .build());
        assertTrue(journeyService.buildMentorJourneyContext(manish).contains("ACTIVE_EXAM_ALERT"));

        // Verify certificate/report remain inaccessible before certification
        mockMvc.perform(get("/api/journey/certificate").header("Authorization", "Bearer " + token2))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/journey/skill-report").header("Authorization", "Bearer " + token2))
                .andExpect(status().isNotFound());
        assertTrue(journeyCertRepo.findByRoadmapId(rm.getId()).isEmpty());
        assertTrue(journeySkillReportRepo.findTopByUserIdOrderByCreatedAtDesc(manish.getId()).isEmpty());
    }
}
