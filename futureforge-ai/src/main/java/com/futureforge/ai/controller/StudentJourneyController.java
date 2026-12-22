package com.futureforge.ai.controller;

import com.futureforge.ai.dto.response.ApiResponse;
import com.futureforge.ai.entity.User;
import com.futureforge.ai.service.StudentJourneyService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequiredArgsConstructor
public class StudentJourneyController {

    private final StudentJourneyService journeyService;

    @GetMapping("/api/journey/status")
    public ResponseEntity<ApiResponse<Map<String, Object>>> status(@AuthenticationPrincipal User user) {
        return ResponseEntity.ok(ApiResponse.success(journeyService.getJourneyStatus(user)));
    }

    @PostMapping("/api/journey/initial-assessment/start")
    public ResponseEntity<ApiResponse<Map<String, Object>>> startInitial(@AuthenticationPrincipal User user) {
        return ResponseEntity.ok(ApiResponse.success(journeyService.startInitialAssessment(user)));
    }

    @GetMapping("/api/journey/initial-assessment")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getInitial(@AuthenticationPrincipal User user) {
        return ResponseEntity.ok(ApiResponse.success(journeyService.getInitialAssessment(user)));
    }

    @PostMapping("/api/journey/initial-assessment/submit")
    public ResponseEntity<ApiResponse<Map<String, Object>>> submitInitial(
            @AuthenticationPrincipal User user,
            @RequestBody AnswersRequest request) {
        return ResponseEntity.ok(ApiResponse.success(journeyService.submitInitialAssessment(user, request.getAnswers())));
    }

    @PostMapping("/api/journey/domains/recommend")
    public ResponseEntity<ApiResponse<?>> recommendDomains(@AuthenticationPrincipal User user) {
        return ResponseEntity.ok(ApiResponse.success(journeyService.recommendDomains(user)));
    }

    @GetMapping("/api/journey/domains")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getDomains(@AuthenticationPrincipal User user) {
        return ResponseEntity.ok(ApiResponse.success(journeyService.getDomainState(user)));
    }

    @PostMapping("/api/journey/domains/select")
    public ResponseEntity<ApiResponse<Map<String, Object>>> selectDomain(
            @AuthenticationPrincipal User user,
            @Valid @RequestBody SelectDomainRequest request) {
        return ResponseEntity.ok(ApiResponse.success(
                "Domain selected and personalized roadmap generated",
                journeyService.selectDomainAndGenerateRoadmap(user, request.getDomainName(), request.isCustom())
        ));
    }

    @GetMapping("/api/journey/roadmap")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getRoadmap(@AuthenticationPrincipal User user) {
        return ResponseEntity.ok(ApiResponse.success(journeyService.getRoadmapOverview(user)));
    }

    @GetMapping("/api/journey/roadmap/steps/{stepId}")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getStep(
            @AuthenticationPrincipal User user,
            @PathVariable Long stepId) {
        return ResponseEntity.ok(ApiResponse.success(journeyService.getUnlockedStepDetail(user, stepId)));
    }

    @PostMapping("/api/journey/roadmap/steps/{stepId}/start")
    public ResponseEntity<ApiResponse<Map<String, Object>>> startStep(
            @AuthenticationPrincipal User user,
            @PathVariable Long stepId) {
        return ResponseEntity.ok(ApiResponse.success(journeyService.markStepStarted(user, stepId)));
    }

    @PostMapping("/api/journey/roadmap/steps/{stepId}/assessment/start")
    public ResponseEntity<ApiResponse<Map<String, Object>>> startStepAssessment(
            @AuthenticationPrincipal User user,
            @PathVariable Long stepId) {
        return ResponseEntity.ok(ApiResponse.success(journeyService.startStepAssessment(user, stepId)));
    }

    @PostMapping("/api/journey/roadmap/steps/{stepId}/assessment/submit")
    public ResponseEntity<ApiResponse<Map<String, Object>>> submitStepAssessment(
            @AuthenticationPrincipal User user,
            @PathVariable Long stepId,
            @RequestBody AnswersRequest request) {
        return ResponseEntity.ok(ApiResponse.success(
                journeyService.submitStepAssessment(user, stepId, request.getAnswers())
        ));
    }

    @GetMapping("/api/journey/assessments/history")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getHistory(@AuthenticationPrincipal User user) {
        return ResponseEntity.ok(ApiResponse.success(journeyService.getAssessmentHistory(user)));
    }

    @GetMapping("/api/journey/final-exams")
    public ResponseEntity<ApiResponse<?>> getFinalExams(@AuthenticationPrincipal User user) {
        return ResponseEntity.ok(ApiResponse.success(journeyService.getFinalExams(user)));
    }

    @PostMapping("/api/journey/final-exams/{tier}/start")
    public ResponseEntity<ApiResponse<Map<String, Object>>> startFinalExam(
            @AuthenticationPrincipal User user,
            @PathVariable String tier) {
        return ResponseEntity.ok(ApiResponse.success(journeyService.startFinalExam(user, tier)));
    }

    @PostMapping("/api/journey/final-exams/{tier}/submit")
    public ResponseEntity<ApiResponse<Map<String, Object>>> submitFinalExam(
            @AuthenticationPrincipal User user,
            @PathVariable String tier,
            @RequestBody AnswersRequest request) {
        return ResponseEntity.ok(ApiResponse.success(
                journeyService.submitFinalExam(user, tier, request.getAnswers())
        ));
    }

    @GetMapping("/api/journey/certificate")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getCertificate(@AuthenticationPrincipal User user) {
        return ResponseEntity.ok(ApiResponse.success(journeyService.getCertificate(user)));
    }

    @GetMapping("/api/journey/certificate/pdf")
    public ResponseEntity<byte[]> getCertificatePdf(@AuthenticationPrincipal User user) {
        byte[] pdf = journeyService.getCertificatePdf(user);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=FutureForge_Certificate.pdf")
                .contentType(MediaType.APPLICATION_PDF)
                .body(pdf);
    }

    @GetMapping("/api/public/certificates/{certificateCode}")
    public ResponseEntity<ApiResponse<Map<String, Object>>> verifyPublic(@PathVariable String certificateCode) {
        return ResponseEntity.ok(ApiResponse.success(journeyService.verifyCertificatePublic(certificateCode)));
    }

    @GetMapping("/api/journey/skill-report")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getSkillReport(@AuthenticationPrincipal User user) {
        return ResponseEntity.ok(ApiResponse.success(journeyService.getSkillReport(user)));
    }

    @GetMapping("/api/journey/consent")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getConsent(@AuthenticationPrincipal User user) {
        return ResponseEntity.ok(ApiResponse.success(journeyService.getConsent(user)));
    }

    @PutMapping("/api/journey/consent")
    public ResponseEntity<ApiResponse<Map<String, Object>>> updateConsent(
            @AuthenticationPrincipal User user,
            @Valid @RequestBody ConsentRequest request) {
        return ResponseEntity.ok(ApiResponse.success(journeyService.updateConsent(user, request.getShareWithHr())));
    }

    @GetMapping("/api/journey/opportunities")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getOpportunities(@AuthenticationPrincipal User user) {
        return ResponseEntity.ok(ApiResponse.success(journeyService.getCareerOpportunities(user)));
    }

    @Data
    public static class AnswersRequest {
        private List<Integer> answers;
    }

    @Data
    public static class SelectDomainRequest {
        @NotBlank
        private String domainName;
        private boolean custom;
    }

    @Data
    public static class ConsentRequest {
        @NotNull
        private Boolean shareWithHr;
    }
}
