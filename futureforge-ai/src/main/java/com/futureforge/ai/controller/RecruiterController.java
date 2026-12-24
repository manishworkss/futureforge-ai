package com.futureforge.ai.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.futureforge.ai.dto.response.ApiResponse;
import com.futureforge.ai.entity.*;
import com.futureforge.ai.exception.BadRequestException;
import com.futureforge.ai.exception.ResourceNotFoundException;
import com.futureforge.ai.repository.*;
import com.futureforge.ai.service.EmailService;
import com.futureforge.ai.service.StudentJourneyService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Fully isolated Recruiter Portal API.
 * Strictly restricted to Role.RECRUITER and operates exclusively on recruiter_* tables.
 */
@RestController
@RequestMapping("/api/recruiter")
@RequiredArgsConstructor
@Tag(name = "Recruiter Portal", description = "Isolated recruiter profile, jobs, and interview scheduling API")
@SecurityRequirement(name = "bearerAuth")
public class RecruiterController {

    private final RecruiterProfileRepository recruiterProfileRepository;
    private final RecruiterJobRepository recruiterJobRepository;
    private final RecruiterInterviewRepository recruiterInterviewRepository;
    private final JourneyCandidateMatchRepository candidateMatchRepository;
    private final JourneyStudentConsentRepository studentConsentRepository;
    private final JourneySkillReportRepository skillReportRepository;
    private final JourneyFinalExamRepository finalExamRepository;
    private final JourneyInterviewInvitationRepository interviewInvitationRepository;
    private final StudentJourneyService studentJourneyService;
    private final EmailService emailService;
    private final ObjectMapper objectMapper;

    private RecruiterProfile getOrCreateProfile(User recruiter) {
        return recruiterProfileRepository.findByUserId(recruiter.getId())
                .orElseGet(() -> recruiterProfileRepository.save(
                        RecruiterProfile.builder().user(recruiter).build()
                ));
    }

    @GetMapping("/overview")
    @Operation(summary = "Get isolated recruiter dashboard metrics")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getOverview(@AuthenticationPrincipal User recruiter) {
        RecruiterProfile profile = getOrCreateProfile(recruiter);
        long openJobs = recruiterJobRepository.countByRecruiterId(profile.getId());
        long scheduledInterviews = recruiterInterviewRepository.countByRecruiterId(profile.getId());
        boolean profileComplete = !profile.getCompanyName().isBlank() && !profile.getDesignation().isBlank();
        return ResponseEntity.ok(ApiResponse.success(Map.of(
                "openJobs", openJobs,
                "scheduledInterviews", scheduledInterviews,
                "profileComplete", profileComplete,
                "companyName", profile.getCompanyName()
        )));
    }

    @GetMapping("/profile")
    @Operation(summary = "Get recruiter company profile")
    public ResponseEntity<ApiResponse<RecruiterProfileDto>> getProfile(@AuthenticationPrincipal User recruiter) {
        return ResponseEntity.ok(ApiResponse.success(RecruiterProfileDto.from(getOrCreateProfile(recruiter))));
    }

    @PutMapping("/profile")
    @Operation(summary = "Update recruiter company profile")
    public ResponseEntity<ApiResponse<RecruiterProfileDto>> updateProfile(
            @AuthenticationPrincipal User recruiter,
            @Valid @RequestBody UpdateRecruiterProfileRequest req) {
        RecruiterProfile profile = getOrCreateProfile(recruiter);
        profile.setCompanyName(req.getCompanyName().trim());
        profile.setDesignation(req.getDesignation().trim());
        profile.setCompanyWebsite(req.getCompanyWebsite() != null ? req.getCompanyWebsite().trim() : "");
        profile.setCompanySize(req.getCompanySize() != null ? req.getCompanySize().trim() : "");
        profile.setLocation(req.getLocation() != null ? req.getLocation().trim() : "");
        profile.setHiringDomains(req.getHiringDomains() != null ? req.getHiringDomains().trim() : "");
        profile = recruiterProfileRepository.save(profile);
        studentJourneyService.syncMatchesForRecruiter(profile);
        return ResponseEntity.ok(ApiResponse.success("Recruiter profile updated", RecruiterProfileDto.from(profile)));
    }

    @GetMapping("/jobs")
    @Operation(summary = "List jobs posted by current recruiter")
    public ResponseEntity<ApiResponse<List<RecruiterJobDto>>> listJobs(@AuthenticationPrincipal User recruiter) {
        RecruiterProfile profile = getOrCreateProfile(recruiter);
        List<RecruiterJobDto> jobs = recruiterJobRepository.findByRecruiterIdOrderByCreatedAtDesc(profile.getId())
                .stream()
                .map(RecruiterJobDto::from)
                .toList();
        return ResponseEntity.ok(ApiResponse.success(jobs));
    }

    @PostMapping("/jobs")
    @Operation(summary = "Create a new job requisition")
    public ResponseEntity<ApiResponse<RecruiterJobDto>> createJob(
            @AuthenticationPrincipal User recruiter,
            @Valid @RequestBody CreateJobRequest req) {
        RecruiterProfile profile = getOrCreateProfile(recruiter);
        RecruiterJob job = recruiterJobRepository.save(RecruiterJob.builder()
                .recruiter(profile)
                .title(req.getTitle().trim())
                .domain(req.getDomain().trim())
                .location(req.getLocation().trim())
                .employmentType(req.getEmploymentType().trim())
                .status("OPEN")
                .build());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Role posted", RecruiterJobDto.from(job)));
    }

    @DeleteMapping("/jobs/{id}")
    @Operation(summary = "Delete a recruiter-owned job requisition")
    public ResponseEntity<ApiResponse<Void>> deleteJob(
            @AuthenticationPrincipal User recruiter,
            @PathVariable Long id) {
        RecruiterProfile profile = getOrCreateProfile(recruiter);
        RecruiterJob job = recruiterJobRepository.findByIdAndRecruiterId(id, profile.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Job requisition not found"));
        recruiterJobRepository.delete(job);
        return ResponseEntity.ok(ApiResponse.success("Role removed", null));
    }

    @GetMapping("/interviews")
    @Operation(summary = "List interviews scheduled by current recruiter")
    public ResponseEntity<ApiResponse<List<RecruiterInterviewDto>>> listInterviews(@AuthenticationPrincipal User recruiter) {
        RecruiterProfile profile = getOrCreateProfile(recruiter);
        List<RecruiterInterviewDto> list = recruiterInterviewRepository
                .findByRecruiterIdOrderByCreatedAtDesc(profile.getId())
                .stream()
                .map(RecruiterInterviewDto::from)
                .toList();
        return ResponseEntity.ok(ApiResponse.success(list));
    }

    @PostMapping("/interviews")
    @Operation(summary = "Schedule an interview inside the recruiter's isolated workspace")
    public ResponseEntity<ApiResponse<RecruiterInterviewDto>> scheduleInterview(
            @AuthenticationPrincipal User recruiter,
            @Valid @RequestBody CreateInterviewRequest req) {
        RecruiterProfile profile = getOrCreateProfile(recruiter);
        RecruiterInterview interview = recruiterInterviewRepository.save(RecruiterInterview.builder()
                .recruiter(profile)
                .candidateName(req.getCandidateName().trim())
                .candidateEmail(req.getCandidateEmail().trim().toLowerCase())
                .targetRole(req.getTargetRole().trim())
                .scheduledAt(req.getScheduledAt().trim())
                .interviewMode(req.getInterviewMode().trim())
                .notes(req.getNotes() != null ? req.getNotes().trim() : "")
                .status("SCHEDULED")
                .build());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Interview scheduled", RecruiterInterviewDto.from(interview)));
    }

    @DeleteMapping("/interviews/{id}")
    @Operation(summary = "Cancel/delete a recruiter-owned interview")
    public ResponseEntity<ApiResponse<Void>> deleteInterview(
            @AuthenticationPrincipal User recruiter,
            @PathVariable Long id) {
        RecruiterProfile profile = getOrCreateProfile(recruiter);
        RecruiterInterview interview = recruiterInterviewRepository.findByIdAndRecruiterId(id, profile.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Interview not found"));
        recruiterInterviewRepository.delete(interview);
        return ResponseEntity.ok(ApiResponse.success("Interview removed", null));
    }

    // ---- Verified Certified Candidates (Consent-Gated) ----

    @GetMapping("/verified-candidates")
    @Operation(summary = "List certified students who explicitly consented to share their verified profile with HR partners")
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> listVerifiedCandidates(
            @AuthenticationPrincipal User recruiter) {
        RecruiterProfile profile = getOrCreateProfile(recruiter);
        List<JourneyCandidateMatch> matches = candidateMatchRepository
                .findByRecruiterIdOrderByMatchScoreDesc(profile.getId());

        List<Map<String, Object>> result = new ArrayList<>();
        for (JourneyCandidateMatch m : matches) {
            User student = m.getStudent();
            boolean consented = studentConsentRepository.findByUserId(student.getId())
                    .map(c -> Boolean.TRUE.equals(c.getShareWithHr()))
                    .orElse(false);
            if (!consented) {
                continue;
            }

            JourneyCertificate cert = m.getCertificate();
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("matchId", m.getId());
            item.put("studentName", student.getFullName());
            item.put("studentEmail", student.getEmail());
            item.put("domainName", cert.getDomainName());
            item.put("certificationTitle", cert.getCertificationTitle());
            item.put("achievementLevel", cert.getAchievementLevel());
            item.put("certificateCode", cert.getCertificateCode());
            item.put("verificationUrl", cert.getVerificationUrl());
            item.put("issuedAt", cert.getIssuedAt());
            item.put("matchScore", m.getMatchScore());
            item.put("status", m.getStatus());
            item.put("matchedSkills", parseJsonArraySafe(m.getMatchedSkillsJson()));
            item.put("competencies", parseJsonArraySafe(cert.getCompetenciesJson()));

            Map<String, Integer> finalScores = new LinkedHashMap<>();
            if (cert.getRoadmap() != null) {
                for (JourneyFinalExam fe : finalExamRepository.findByUserIdAndRoadmapId(student.getId(), cert.getRoadmap().getId())) {
                    finalScores.put(fe.getTier(), fe.getBestScorePct());
                }
            }
            item.put("finalExamScores", finalScores);

            skillReportRepository.findByCertificateId(cert.getId()).ifPresent(sr -> {
                JsonNode reportNode = parseJsonNodeSafe(sr.getReportJson());
                item.put("initialLevel", reportNode.path("initialLevel").asText(""));
                item.put("initialScore", reportNode.path("initialScore").asText(""));
                item.put("averageStepScorePct", reportNode.path("averageStepScorePct").asInt(0));
                item.put("completedMilestones", reportNode.path("completedMilestones").asInt(0));
                item.put("summary", reportNode.path("aiNarrative").path("professionalSummary").asText(""));
                item.put("recommendedRoles", reportNode.path("aiNarrative").path("recommendedJobRoles"));
                item.put("jobReadiness", reportNode.path("aiNarrative").path("jobReadinessEvaluation").asText(""));
            });

            result.add(item);
        }
        return ResponseEntity.ok(ApiResponse.success(result));
    }

    @PostMapping("/verified-candidates/{matchId}/shortlist")
    @Operation(summary = "Shortlist a consented verified candidate")
    public ResponseEntity<ApiResponse<Map<String, Object>>> shortlistCandidate(
            @AuthenticationPrincipal User recruiter,
            @PathVariable Long matchId) {
        RecruiterProfile profile = getOrCreateProfile(recruiter);
        JourneyCandidateMatch match = candidateMatchRepository.findByIdAndRecruiterId(matchId, profile.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Candidate match not found"));
        ensureStudentConsented(match.getStudent().getId());

        match.setStatus("SHORTLISTED");
        candidateMatchRepository.save(match);
        return ResponseEntity.ok(ApiResponse.success("Candidate shortlisted", Map.of(
                "matchId", match.getId(),
                "status", match.getStatus()
        )));
    }

    @PostMapping("/verified-candidates/{matchId}/invite")
    @Operation(summary = "Send an interview invitation to a consented verified candidate")
    public ResponseEntity<ApiResponse<Map<String, Object>>> inviteVerifiedCandidate(
            @AuthenticationPrincipal User recruiter,
            @PathVariable Long matchId,
            @Valid @RequestBody InviteCandidateRequest req) {
        RecruiterProfile profile = getOrCreateProfile(recruiter);
        JourneyCandidateMatch match = candidateMatchRepository.findByIdAndRecruiterId(matchId, profile.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Candidate match not found"));
        ensureStudentConsented(match.getStudent().getId());

        JourneyInterviewInvitation invitation = interviewInvitationRepository.save(
                JourneyInterviewInvitation.builder()
                        .candidateMatch(match)
                        .student(match.getStudent())
                        .recruiter(profile)
                        .roleTitle(req.getRoleTitle().trim())
                        .scheduledAt(req.getScheduledAt().trim())
                        .interviewMode(req.getInterviewMode().trim())
                        .message(req.getMessage() != null ? req.getMessage().trim() : "")
                        .status("INVITED")
                        .build()
        );

        match.setStatus("INTERVIEW_SENT");
        candidateMatchRepository.save(match);

        User student = match.getStudent();
        emailService.sendInterviewInvitationEmail(
                student.getEmail(),
                student.getFullName(),
                profile.getCompanyName(),
                invitation.getRoleTitle(),
                invitation.getScheduledAt(),
                invitation.getInterviewMode(),
                invitation.getMessage()
        );

        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                "Interview invitation sent",
                Map.of(
                        "invitationId", invitation.getId(),
                        "matchId", match.getId(),
                        "status", match.getStatus(),
                        "roleTitle", invitation.getRoleTitle(),
                        "scheduledAt", invitation.getScheduledAt()
                )
        ));
    }

    private void ensureStudentConsented(Long studentUserId) {
        boolean consented = studentConsentRepository.findByUserId(studentUserId)
                .map(c -> Boolean.TRUE.equals(c.getShareWithHr()))
                .orElse(false);
        if (!consented) {
            throw new BadRequestException("Candidate has revoked HR data-sharing consent.");
        }
    }

    private JsonNode parseJsonNodeSafe(String json) {
        if (json == null || json.isBlank()) return objectMapper.createObjectNode();
        try {
            return objectMapper.readTree(json);
        } catch (Exception e) {
            return objectMapper.createObjectNode();
        }
    }

    private JsonNode parseJsonArraySafe(String json) {
        if (json == null || json.isBlank()) return objectMapper.createArrayNode();
        try {
            JsonNode n = objectMapper.readTree(json);
            return n.isArray() ? n : objectMapper.createArrayNode();
        } catch (Exception e) {
            return objectMapper.createArrayNode();
        }
    }

    // ---- DTOs ----

    @Data
    public static class InviteCandidateRequest {
        @NotBlank @Size(max = 150)
        private String roleTitle;
        @NotBlank @Size(max = 60)
        private String scheduledAt;
        @NotBlank @Size(max = 80)
        private String interviewMode;
        @Size(max = 500)
        private String message;
    }

    @Data
    public static class UpdateRecruiterProfileRequest {
        @NotBlank(message = "Company name is required")
        @Size(max = 150)
        private String companyName;

        @NotBlank(message = "Designation is required")
        @Size(max = 120)
        private String designation;

        @Size(max = 255)
        private String companyWebsite;

        @Size(max = 50)
        private String companySize;

        @Size(max = 120)
        private String location;

        @Size(max = 500)
        private String hiringDomains;
    }

    @Data
    public static class CreateJobRequest {
        @NotBlank @Size(max = 150)
        private String title;
        @NotBlank @Size(max = 120)
        private String domain;
        @NotBlank @Size(max = 120)
        private String location;
        @NotBlank @Size(max = 50)
        private String employmentType;
    }

    @Data
    public static class CreateInterviewRequest {
        @NotBlank @Size(max = 120)
        private String candidateName;
        @NotBlank @Email @Size(max = 150)
        private String candidateEmail;
        @NotBlank @Size(max = 150)
        private String targetRole;
        @NotBlank @Size(max = 60)
        private String scheduledAt;
        @NotBlank @Size(max = 80)
        private String interviewMode;
        @Size(max = 500)
        private String notes;
    }

    public record RecruiterProfileDto(
            Long id,
            String companyName,
            String designation,
            String companyWebsite,
            String companySize,
            String location,
            String hiringDomains,
            LocalDateTime updatedAt
    ) {
        static RecruiterProfileDto from(RecruiterProfile p) {
            return new RecruiterProfileDto(
                    p.getId(), p.getCompanyName(), p.getDesignation(),
                    p.getCompanyWebsite(), p.getCompanySize(),
                    p.getLocation(), p.getHiringDomains(), p.getUpdatedAt()
            );
        }
    }

    public record RecruiterJobDto(
            Long id,
            String title,
            String domain,
            String location,
            String employmentType,
            String status,
            LocalDateTime createdAt
    ) {
        static RecruiterJobDto from(RecruiterJob j) {
            return new RecruiterJobDto(
                    j.getId(), j.getTitle(), j.getDomain(),
                    j.getLocation(), j.getEmploymentType(), j.getStatus(), j.getCreatedAt()
            );
        }
    }

    public record RecruiterInterviewDto(
            Long id,
            String candidateName,
            String candidateEmail,
            String targetRole,
            String scheduledAt,
            String interviewMode,
            String status,
            String notes,
            LocalDateTime createdAt
    ) {
        static RecruiterInterviewDto from(RecruiterInterview i) {
            return new RecruiterInterviewDto(
                    i.getId(), i.getCandidateName(), i.getCandidateEmail(),
                    i.getTargetRole(), i.getScheduledAt(), i.getInterviewMode(),
                    i.getStatus(), i.getNotes(), i.getCreatedAt()
            );
        }
    }
}
