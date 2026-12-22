package com.futureforge.ai;

import com.futureforge.ai.entity.RecruiterProfile;
import com.futureforge.ai.entity.User;
import com.futureforge.ai.entity.enums.AuthProvider;
import com.futureforge.ai.entity.enums.Role;
import com.futureforge.ai.repository.RecruiterProfileRepository;
import com.futureforge.ai.repository.UserRepository;
import com.futureforge.ai.service.JwtService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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
    private JwtService jwtService;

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
}
