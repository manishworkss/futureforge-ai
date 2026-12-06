package com.futureforge.ai.controller;

import com.futureforge.ai.dto.request.AssessmentSubmitRequest;
import com.futureforge.ai.dto.request.CodeEvaluationRequest;
import com.futureforge.ai.dto.response.ApiResponse;
import com.futureforge.ai.dto.response.AssessmentResponse;
import com.futureforge.ai.dto.response.AssessmentResultResponse;
import com.futureforge.ai.dto.response.CodeEvaluationResponse;
import com.futureforge.ai.dto.response.McqQuestion;
import com.futureforge.ai.entity.RevokedToken;
import com.futureforge.ai.entity.User;
import com.futureforge.ai.exception.BadRequestException;
import com.futureforge.ai.exception.UpstreamServiceException;
import com.futureforge.ai.repository.RevokedTokenRepository;
import com.futureforge.ai.service.AiOrchestrationService;
import com.futureforge.ai.service.JwtService;
import com.futureforge.ai.util.AiJsonParser;
import io.jsonwebtoken.JwtException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Date;
import java.util.List;

@RestController
@RequestMapping("/api/assessment")
@RequiredArgsConstructor
@Slf4j
@Tag(name = "Assessment", description = "AI Skill Assessment API")
@SecurityRequirement(name = "bearerAuth")
public class AssessmentController {

    private static final int EXPECTED_MCQ_COUNT = 10;
    private static final int EXPECTED_CODING_COUNT = 2;

    private final AiOrchestrationService aiOrchestrationService;
    private final JwtService jwtService;
    private final AiJsonParser aiJsonParser;
    private final RevokedTokenRepository revokedTokenRepository;

    @GetMapping("/generate")
    @Operation(summary = "Generate a skill assessment for a given domain")
    public ResponseEntity<ApiResponse<AssessmentResponse>> generateAssessment(
            @AuthenticationPrincipal User user,
            @RequestParam("domain") String domain) {

        if (domain == null || domain.isBlank()) {
            throw new BadRequestException("Domain parameter is required");
        }
        String trimmedDomain = domain.trim();

        AssessmentResponse response = null;
        UpstreamServiceException lastError = null;
        for (int attempt = 1; attempt <= 2; attempt++) {
            try {
                String aiJson = aiOrchestrationService.generateAssessment(trimmedDomain);
                AssessmentResponse candidate = aiJsonParser.parseObject(aiJson, AssessmentResponse.class, "assessment");
                validateAssessmentPayload(candidate);
                response = candidate;
                break;
            } catch (UpstreamServiceException ex) {
                lastError = ex;
                log.warn("Assessment generation attempt {} failed validation: {}", attempt, ex.getMessage());
            }
        }

        if (response == null) {
            throw lastError != null ? lastError
                    : new UpstreamServiceException("Failed to generate a valid skill assessment");
        }

        List<Integer> answerKey = response.getMcqs().stream()
                .map(McqQuestion::getCorrectOptionIndex)
                .toList();

        String token = jwtService.generateAssessmentToken(user.getUsername(), trimmedDomain, answerKey);
        response.setAssessmentToken(token);

        // Conceal answer key so correct options are never leaked over network traffic
        response.getMcqs().forEach(q -> q.setCorrectOptionIndex(-1));

        return ResponseEntity.ok(ApiResponse.success(response));
    }

    @PostMapping("/submit")
    @Transactional
    @Operation(summary = "Submit assessment answers for server-side grading and validation")
    public ResponseEntity<ApiResponse<AssessmentResultResponse>> submitAssessment(
            @AuthenticationPrincipal User user,
            @Valid @RequestBody AssessmentSubmitRequest request) {

        List<Integer> answerKey;
        String token = request.getAssessmentToken();
        String jti;
        Date expiration;

        try {
            jti = jwtService.extractJti(token);
            expiration = jwtService.extractExpirationDate(token);
            if (jti != null && revokedTokenRepository.existsByJti(jti)) {
                throw new BadRequestException("Assessment token has already been submitted");
            }
            answerKey = jwtService.extractAssessmentAnswers(
                    token,
                    user.getUsername(),
                    request.getDomain()
            );
        } catch (BadRequestException e) {
            throw e;
        } catch (JwtException e) {
            throw new BadRequestException("Invalid or expired assessment token");
        }

        if (jti != null) {
            LocalDateTime expiresAt = expiration != null
                    ? expiration.toInstant().atZone(ZoneId.systemDefault()).toLocalDateTime()
                    : LocalDateTime.now().plusHours(1);
            revokedTokenRepository.save(RevokedToken.builder()
                    .jti(jti)
                    .expiresAt(expiresAt)
                    .build());
        }

        int correctCount = 0;
        List<Integer> userAnswers = request.getAnswers() != null ? request.getAnswers() : List.of();
        for (int i = 0; i < answerKey.size() && i < userAnswers.size(); i++) {
            if (answerKey.get(i).equals(userAnswers.get(i))) {
                correctCount++;
            }
        }

        int total = answerKey.size();
        double percentage = total > 0 ? (correctCount * 100.0 / total) : 0.0;

        List<String> codingSolutions = request.getCodingAnswers() != null ? request.getCodingAnswers() : List.of();
        String coding1 = !codingSolutions.isEmpty() ? codingSolutions.get(0) : "Not attempted";
        String coding2 = codingSolutions.size() > 1 ? codingSolutions.get(1) : "Not attempted";

        String verifiedContext = String.format("""
                Verified Diagnostic Assessment Performance for Role: %s
                - Technical Multiple-Choice Score: %d / %d (%.0f%%)
                - Challenge 1 Solution:
                %s
                - Challenge 2 Solution:
                %s
                Curriculum Directives:
                If MCQ score is under 60%% or code lacks key logic, enforce foundational modules first.
                If MCQ score is >= 80%% with solid code, accelerate into advanced distributed patterns.
                """, request.getDomain(), correctCount, total, percentage, coding1, coding2);

        AssessmentResultResponse result = AssessmentResultResponse.builder()
                .score(correctCount)
                .total(total)
                .percentage(percentage)
                .assessmentContext(verifiedContext)
                .build();

        return ResponseEntity.ok(ApiResponse.success(result));
    }

    @PostMapping("/evaluate-code")
    @Operation(summary = "Evaluate a code snippet via the AI virtual compiler")
    public ResponseEntity<ApiResponse<CodeEvaluationResponse>> evaluateCode(
            @AuthenticationPrincipal User user,
            @Valid @RequestBody CodeEvaluationRequest request) {

        String aiJson = aiOrchestrationService.evaluateCodeSnippet(
                request.getTaskTitle(),
                request.getTaskDescription(),
                request.getCodeSnippet()
        );
        CodeEvaluationResponse response = aiJsonParser.parseObject(aiJson, CodeEvaluationResponse.class, "code evaluation");
        if (response.getCompilerOutput() == null || response.getFeedback() == null) {
            throw new UpstreamServiceException("AI service returned an incomplete code evaluation payload");
        }
        return ResponseEntity.ok(ApiResponse.success(response));
    }

    private void validateAssessmentPayload(AssessmentResponse response) {
        if (response == null || response.getMcqs() == null || response.getMcqs().size() != EXPECTED_MCQ_COUNT) {
            throw new UpstreamServiceException("Assessment payload must contain exactly " + EXPECTED_MCQ_COUNT + " MCQs");
        }
        for (McqQuestion mcq : response.getMcqs()) {
            if (mcq.getQuestion() == null || mcq.getQuestion().isBlank()
                    || mcq.getOptions() == null || mcq.getOptions().size() < 2) {
                throw new UpstreamServiceException("Assessment MCQ contains invalid options");
            }
            if (mcq.getCorrectOptionIndex() < 0 || mcq.getCorrectOptionIndex() >= mcq.getOptions().size()) {
                throw new UpstreamServiceException("Assessment MCQ contains out-of-bounds answer index");
            }
        }
        if (response.getCoding() == null || response.getCoding().size() != EXPECTED_CODING_COUNT) {
            throw new UpstreamServiceException("Assessment payload must contain exactly " + EXPECTED_CODING_COUNT + " coding tasks");
        }
    }
}
