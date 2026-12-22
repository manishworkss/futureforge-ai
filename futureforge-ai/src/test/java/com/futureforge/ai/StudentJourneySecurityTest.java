package com.futureforge.ai;

import com.futureforge.ai.entity.*;
import com.futureforge.ai.entity.enums.AuthProvider;
import com.futureforge.ai.entity.enums.Role;
import com.futureforge.ai.repository.*;
import com.futureforge.ai.service.JwtService;
import com.futureforge.ai.service.StudentJourneyService;
import com.futureforge.ai.util.JourneySecurityUtils;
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

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class StudentJourneySecurityTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private UserRepository userRepository;
    @Autowired private UserProfileRepository userProfileRepository;
    @Autowired private RecruiterProfileRepository recruiterProfileRepository;
    @Autowired private JourneyInitialAssessmentRepository initialAssessmentRepo;
    @Autowired private JourneyRoadmapRepository roadmapRepo;
    @Autowired private JourneyRoadmapStepRepository stepRepo;
    @Autowired private JourneyCertificateRepository certRepo;
    @Autowired private JourneyStudentConsentRepository consentRepo;
    @Autowired private JourneyCandidateMatchRepository matchRepo;
    @Autowired private JwtService jwtService;
    @Autowired private StudentJourneyService journeyService;

    private User createStudent(String email) {
        User u = userRepository.save(User.builder()
                .fullName("Journey Student")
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
                .education("B.Tech CS")
                .careerGoal("Java Backend Engineer")
                .skillsJson("[\"Java\",\"SQL\"]")
                .interestsJson("[\"Backend\"]")
                .build());
        return u;
    }

    private User createRecruiter(String email, String hiringDomains) {
        User r = userRepository.save(User.builder()
                .fullName("Journey Recruiter")
                .email(email)
                .passwordHash("hashed")
                .provider(AuthProvider.LOCAL)
                .role(Role.RECRUITER)
                .emailVerified(true)
                .isActive(true)
                .tokenVersion(0)
                .build());
        recruiterProfileRepository.save(RecruiterProfile.builder()
                .user(r)
                .companyName("Acme Corp")
                .designation("Hiring Lead")
                .hiringDomains(hiringDomains)
                .build());
        return r;
    }

    @Test
    void lockedStepIsBlockedWith403AndNeverLeaksContent() throws Exception {
        User student = createStudent("lock-test@example.com");
        String token = jwtService.generateAccessToken(student);

        JourneyRoadmap rm = roadmapRepo.save(JourneyRoadmap.builder()
                .user(student)
                .domainName("Java Backend")
                .currentLevel("BEGINNER")
                .targetLevel("JOB_READY")
                .totalSteps(2)
                .estimatedDuration("6 weeks")
                .skillsToAcquireJson("[\"Java\",\"Spring Boot\"]")
                .finalObjectivesJson("[\"Build REST API\"]")
                .status("ACTIVE")
                .build());

        JourneyRoadmapStep step1 = stepRepo.save(JourneyRoadmapStep.builder()
                .roadmap(rm)
                .stepNumber(1)
                .title("Core Java")
                .objective("Master OOP")
                .estimatedTime("2 weeks")
                .learningContentJson("{\"fundamentals\":\"Java OOP basics\"}")
                .practiceJson("{\"miniProject\":\"CLI Task App\"}")
                .resourcesJson("[{\"title\":\"Dev Java\",\"url\":\"https://dev.java/learn/\",\"type\":\"DOCS\"}]")
                .status("AVAILABLE")
                .bestScorePct(0)
                .attemptsCount(0)
                .build());

        JourneyRoadmapStep step2 = stepRepo.save(JourneyRoadmapStep.builder()
                .roadmap(rm)
                .stepNumber(2)
                .title("Spring Security")
                .objective("Secure REST APIs")
                .estimatedTime("2 weeks")
                .learningContentJson("{\"fundamentals\":\"SECRET_LOCKED_CONTENT\"}")
                .practiceJson("{\"miniProject\":\"SECRET_PROJECT\"}")
                .resourcesJson("[{\"title\":\"Spring\",\"url\":\"https://spring.io/guides\",\"type\":\"DOCS\"}]")
                .status("LOCKED")
                .bestScorePct(0)
                .attemptsCount(0)
                .build());

        // Roadmap overview MUST NOT leak locked step learning content
        mockMvc.perform(get("/api/journey/roadmap")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString("SECRET_LOCKED_CONTENT"))));

        // Direct API access to locked step returns 403
        mockMvc.perform(get("/api/journey/roadmap/steps/" + step2.getId())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());

        // Unlocked step returns 200 with full content
        mockMvc.perform(get("/api/journey/roadmap/steps/" + step1.getId())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.title").value("Core Java"))
                .andExpect(jsonPath("$.data.learningContent.fundamentals").value("Java OOP basics"));

        // Direct assessment start on locked step returns 403
        mockMvc.perform(post("/api/journey/roadmap/steps/" + step2.getId() + "/assessment/start")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
    }

    @Test
    void initialAssessmentIsOneTimeAndUnblocksOnlyAfterSubmission() throws Exception {
        User student = createStudent("baseline-once@example.com");
        String token = jwtService.generateAccessToken(student);

        // Domain selection is forbidden before submitting baseline
        mockMvc.perform(get("/api/journey/domains")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());

        initialAssessmentRepo.save(JourneyInitialAssessment.builder()
                .user(student)
                .status("SUBMITTED")
                .totalScore(22)
                .maxScore(30)
                .beginnerScore(8)
                .intermediateScore(8)
                .advancedScore(6)
                .assignedLevel("ADVANCED")
                .questionsJson("[]")
                .analysisJson("{\"summary\":\"Solid baseline\"}")
                .startedAt(LocalDateTime.now().minusMinutes(10))
                .submittedAt(LocalDateTime.now())
                .build());

        // Trying to restart a submitted baseline is rejected with 400
        mockMvc.perform(post("/api/journey/initial-assessment/start")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest());

        // Domain selection is now unlocked
        mockMvc.perform(get("/api/journey/domains")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
    }

    @Test
    void consentGatesRecruiterVisibilityAndPublicVerificationWorks() throws Exception {
        User student = createStudent("consent-test@example.com");
        User recruiter = createRecruiter("hr-consent@example.com", "Java Backend, Spring");
        RecruiterProfile rp = recruiterProfileRepository.findByUserId(recruiter.getId()).orElseThrow();
        String recruiterToken = jwtService.generateAccessToken(recruiter);
        String studentToken = jwtService.generateAccessToken(student);

        JourneyRoadmap rm = roadmapRepo.save(JourneyRoadmap.builder()
                .user(student)
                .domainName("Java Backend")
                .currentLevel("INTERMEDIATE")
                .targetLevel("JOB_READY")
                .totalSteps(1)
                .estimatedDuration("4 weeks")
                .skillsToAcquireJson("[\"Java\",\"Spring Boot\"]")
                .status("COMPLETED")
                .build());

        String code = JourneySecurityUtils.generateCertificateCode(2026);
        String sig = JourneySecurityUtils.hmacSha256Hex(code + "|" + student.getEmail(), "test-secret");
        JourneyCertificate cert = certRepo.save(JourneyCertificate.builder()
                .user(student)
                .roadmap(rm)
                .certificateCode(code)
                .studentName(student.getFullName())
                .domainName("Java Backend")
                .certificationTitle("Certified Java Backend Specialist")
                .achievementLevel("Distinction")
                .competenciesJson("[\"Java\",\"Spring Boot\"]")
                .verificationUrl("http://localhost:3000/verify/" + code)
                .signatureHash(sig)
                .issuedAt(LocalDateTime.now())
                .build());

        // Public verification works without JWT
        mockMvc.perform(get("/api/public/certificates/" + code))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.verified").value(true))
                .andExpect(jsonPath("$.data.certificateCode").value(code));

        // Unknown certificate returns 404
        mockMvc.perform(get("/api/public/certificates/FF-2026-NOTFOUND"))
                .andExpect(status().isNotFound());

        // Without consent, recruiter sees 0 candidates
        mockMvc.perform(get("/api/recruiter/verified-candidates")
                        .header("Authorization", "Bearer " + recruiterToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(0));

        // Grant consent -> sync match -> recruiter sees candidate
        mockMvc.perform(post("/api/journey/domains/select")
                        .header("Authorization", "Bearer " + recruiterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"domainName\":\"Java\",\"custom\":true}"))
                .andExpect(status().isForbidden());

        consentRepo.save(JourneyStudentConsent.builder()
                .user(student)
                .shareWithHr(true)
                .consentedAt(LocalDateTime.now())
                .build());
        journeyService.syncHrMatchesIfConsented(student, cert);

        mockMvc.perform(get("/api/recruiter/verified-candidates")
                        .header("Authorization", "Bearer " + recruiterToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].certificateCode").value(code));

        // Revoke consent -> recruiter immediately sees 0 candidates even though match row exists
        JourneyCandidateMatch existingMatch = matchRepo.findByStudentIdAndRecruiterId(student.getId(), rp.getId()).orElseThrow();
        assertNotNull(existingMatch);

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put("/api/journey/consent")
                        .header("Authorization", "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"shareWithHr\":false}"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/recruiter/verified-candidates")
                        .header("Authorization", "Bearer " + recruiterToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(0));

        // Anti-cheat mentor context flags active exam
        JourneyRoadmapStep activeStep = stepRepo.save(JourneyRoadmapStep.builder()
                .roadmap(rm)
                .stepNumber(2)
                .title("Testing")
                .objective("Unit tests")
                .estimatedTime("1 week")
                .status("IN_PROGRESS")
                .activeQuestionsJson("[{\"question\":\"What is JUnit?\"}]")
                .bestScorePct(0)
                .attemptsCount(0)
                .build());
        assertNotNull(activeStep);
        assertTrue(journeyService.buildMentorJourneyContext(student).contains("ACTIVE_EXAM_ALERT"));
    }

    @Test
    void journeySecurityUtilsDeduplicatesAndSanitizesUrls() {
        List<String> history = List.of("Explain the difference between HashMap and ConcurrentHashMap in Java");
        assertTrue(JourneySecurityUtils.isDuplicateQuestion(
                "Explain the difference between ConcurrentHashMap and HashMap in Java", history, 0.72));
        assertFalse(JourneySecurityUtils.isDuplicateQuestion(
                "How does garbage collection tuning affect P99 latency in JVM services?", history, 0.72));

        assertNull(JourneySecurityUtils.sanitizeResourceUrl("http://localhost:8080/internal"));
        assertNull(JourneySecurityUtils.sanitizeResourceUrl("https://example.com/fake-course"));
        assertNull(JourneySecurityUtils.sanitizeResourceUrl("javascript:alert(1)"));
        assertEquals("https://dev.java/learn/", JourneySecurityUtils.sanitizeResourceUrl("https://dev.java/learn/"));

        String sig1 = JourneySecurityUtils.hmacSha256Hex("payload", "secret");
        String sig2 = JourneySecurityUtils.hmacSha256Hex("payload", "secret");
        String sig3 = JourneySecurityUtils.hmacSha256Hex("tampered", "secret");
        assertEquals(sig1, sig2);
        assertNotEquals(sig1, sig3);
        assertEquals(64, sig1.length());
    }
}
