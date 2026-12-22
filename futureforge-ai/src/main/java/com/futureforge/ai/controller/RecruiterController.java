package com.futureforge.ai.controller;

import com.futureforge.ai.dto.response.ApiResponse;
import com.futureforge.ai.entity.RecruiterInterview;
import com.futureforge.ai.entity.RecruiterJob;
import com.futureforge.ai.entity.RecruiterProfile;
import com.futureforge.ai.entity.User;
import com.futureforge.ai.exception.ResourceNotFoundException;
import com.futureforge.ai.repository.RecruiterInterviewRepository;
import com.futureforge.ai.repository.RecruiterJobRepository;
import com.futureforge.ai.repository.RecruiterProfileRepository;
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

    // ---- DTOs ----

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
