package com.futureforge.ai;

import com.futureforge.ai.entity.*;
import com.futureforge.ai.entity.enums.AuthProvider;
import com.futureforge.ai.entity.enums.Role;
import com.futureforge.ai.repository.*;
import com.futureforge.ai.service.EmailService;
import com.futureforge.ai.service.JwtService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class RecruiterPortalIsolationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RecruiterProfileRepository recruiterProfileRepository;

    @Autowired
    private JourneyCertificateRepository certificateRepository;

    @Autowired
    private JourneyStudentConsentRepository consentRepository;

    @Autowired
    private JourneyRoadmapRepository journeyRoadmapRepository;

    @Autowired
    private JourneyCandidateMatchRepository candidateMatchRepository;

    @Autowired
    private JwtService jwtService;

    @MockBean
    private EmailService emailService;

    @Test
    void enforcesStrictCrossPortalIsolation() throws Exception {
        User student = userRepository.save(User.builder()
                .fullName("Student Tester")
                .email("student-isolation@example.com")
                .passwordHash("hashed")
                .provider(AuthProvider.LOCAL)
                .role(Role.USER)
                .emailVerified(true)
                .isActive(true)
                .tokenVersion(0)
                .build());

        User recruiter = userRepository.save(User.builder()
                .fullName("Recruiter Tester")
                .email("recruiter-isolation@example.com")
                .passwordHash("hashed")
                .provider(AuthProvider.LOCAL)
                .role(Role.RECRUITER)
                .emailVerified(true)
                .isActive(true)
                .tokenVersion(0)
                .build());

        recruiterProfileRepository.save(RecruiterProfile.builder().user(recruiter).build());

        String studentToken = jwtService.generateAccessToken(student);
        String recruiterToken = jwtService.generateAccessToken(recruiter);

        // Student cannot access Recruiter Portal API
        mockMvc.perform(get("/api/recruiter/profile")
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isForbidden());

        // Recruiter cannot access Student Profile API
        mockMvc.perform(get("/api/profile")
                        .header("Authorization", "Bearer " + recruiterToken))
                .andExpect(status().isForbidden());

        // Recruiter can access own Recruiter Portal API
        mockMvc.perform(get("/api/recruiter/profile")
                        .header("Authorization", "Bearer " + recruiterToken))
                .andExpect(status().isOk());
    }

    @Test
    void syncsNewRecruiterWithConsentedStudentsOnlyAndSendsInviteEmail() throws Exception {
        User optedIn = userRepository.save(User.builder()
                .fullName("Consented Student")
                .email("consented@example.com")
                .passwordHash("hashed")
                .provider(AuthProvider.LOCAL)
                .role(Role.USER)
                .emailVerified(true)
                .isActive(true)
                .tokenVersion(0)
                .build());

        User privateStudent = userRepository.save(User.builder()
                .fullName("Private Student")
                .email("private@example.com")
                .passwordHash("hashed")
                .provider(AuthProvider.LOCAL)
                .role(Role.USER)
                .emailVerified(true)
                .isActive(true)
                .tokenVersion(0)
                .build());

        JourneyRoadmap rm1 = journeyRoadmapRepository.save(JourneyRoadmap.builder()
                .user(optedIn)
                .domainName("Java Backend Engineering")
                .currentLevel("BEGINNER")
                .targetLevel("ADVANCED")
                .totalSteps(6)
                .status("COMPLETED")
                .build());
        JourneyRoadmap rm2 = journeyRoadmapRepository.save(JourneyRoadmap.builder()
                .user(privateStudent)
                .domainName("Java Backend Engineering")
                .currentLevel("BEGINNER")
                .targetLevel("ADVANCED")
                .totalSteps(6)
                .status("COMPLETED")
                .build());

        certificateRepository.save(JourneyCertificate.builder()
                .user(optedIn)
                .roadmap(rm1)
                .certificateCode("FF-2026-OPTED001")
                .studentName("Consented Student")
                .domainName("Java Backend Engineering")
                .certificationTitle("Certified Java Backend Engineer")
                .achievementLevel("ADVANCED")
                .competenciesJson("[\"Java\",\"Spring Boot\",\"MySQL\"]")
                .signatureHash("sig1")
                .verificationUrl("http://localhost:3000/verify/FF-2026-OPTED001")
                .issuedAt(LocalDateTime.now())
                .build());
        certificateRepository.save(JourneyCertificate.builder()
                .user(privateStudent)
                .roadmap(rm2)
                .certificateCode("FF-2026-PRIV0002")
                .studentName("Private Student")
                .domainName("Java Backend Engineering")
                .certificationTitle("Certified Java Backend Engineer")
                .achievementLevel("ADVANCED")
                .competenciesJson("[\"Java\",\"Spring Boot\"]")
                .signatureHash("sig2")
                .verificationUrl("http://localhost:3000/verify/FF-2026-PRIV0002")
                .issuedAt(LocalDateTime.now())
                .build());

        consentRepository.save(JourneyStudentConsent.builder()
                .user(optedIn)
                .shareWithHr(true)
                .consentedAt(LocalDateTime.now())
                .build());
        consentRepository.save(JourneyStudentConsent.builder()
                .user(privateStudent)
                .shareWithHr(false)
                .build());

        // New recruiter registers AFTER students already certified & consented
        User recruiter = userRepository.save(User.builder()
                .fullName("Late Recruiter")
                .email("late-hr@example.com")
                .passwordHash("hashed")
                .provider(AuthProvider.LOCAL)
                .role(Role.RECRUITER)
                .emailVerified(true)
                .isActive(true)
                .tokenVersion(0)
                .build());
        String recruiterToken = jwtService.generateAccessToken(recruiter);

        // Updating recruiter profile triggers sync across opted-in certified students only
        mockMvc.perform(put("/api/recruiter/profile")
                        .header("Authorization", "Bearer " + recruiterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "companyName": "Acme Cloud",
                                  "designation": "Engineering Hiring Lead",
                                  "hiringDomains": "Java, Spring Boot, Backend"
                                }
                                """))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/recruiter/verified-candidates")
                        .header("Authorization", "Bearer " + recruiterToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(1)))
                .andExpect(jsonPath("$.data[0].certificateCode").value("FF-2026-OPTED001"));

        Long matchId = candidateMatchRepository.findAll().get(0).getId();

        mockMvc.perform(post("/api/recruiter/verified-candidates/" + matchId + "/invite")
                        .header("Authorization", "Bearer " + recruiterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "roleTitle": "Backend Engineer",
                                  "scheduledAt": "2026-12-30 14:00 IST",
                                  "interviewMode": "Video",
                                  "message": "Impressed by your verified Java mastery!"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("INTERVIEW_SENT"));

        verify(emailService).sendInterviewInvitationEmail(
                eq("consented@example.com"),
                eq("Consented Student"),
                eq("Acme Cloud"),
                eq("Backend Engineer"),
                eq("2026-12-30 14:00 IST"),
                eq("Video"),
                eq("Impressed by your verified Java mastery!")
        );
    }
}
