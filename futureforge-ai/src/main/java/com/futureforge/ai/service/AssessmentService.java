package com.futureforge.ai.service;

import com.futureforge.ai.dto.request.AssessmentSubmitRequest;
import com.futureforge.ai.dto.request.CodeEvaluationRequest;
import com.futureforge.ai.dto.response.AssessmentResponse;
import com.futureforge.ai.dto.response.AssessmentResultResponse;
import com.futureforge.ai.dto.response.CodeEvaluationResponse;
import com.futureforge.ai.dto.response.McqQuestion;
import com.futureforge.ai.entity.AssessmentAttempt;
import com.futureforge.ai.entity.RevokedToken;
import com.futureforge.ai.entity.User;
import com.futureforge.ai.exception.BadRequestException;
import com.futureforge.ai.exception.UpstreamServiceException;
import com.futureforge.ai.repository.AssessmentAttemptRepository;
import com.futureforge.ai.repository.RevokedTokenRepository;
import com.futureforge.ai.util.AiJsonParser;
import io.jsonwebtoken.JwtException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Date;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class AssessmentService {

    private static final int EXPECTED_MCQ_COUNT = 10;
    private static final int EXPECTED_CODING_COUNT = 2;
    private static final int MAX_CODING_SOLUTION_LENGTH = 2500;

    private final AiOrchestrationService aiOrchestrationService;
    private final JwtService jwtService;
    private final AiJsonParser aiJsonParser;
    private final RevokedTokenRepository revokedTokenRepository;
    private final AssessmentAttemptRepository assessmentAttemptRepository;
    private final AuthRateLimiter authRateLimiter;
    private final TransactionTemplate transactionTemplate;

    public AssessmentResponse generateAssessment(User user, String domain) {
        if (domain == null || domain.isBlank()) {
            throw new BadRequestException("Domain parameter is required");
        }
        String trimmedDomain = domain.trim();
        if (trimmedDomain.length() > 150) {
            trimmedDomain = trimmedDomain.substring(0, 150);
        }

        authRateLimiter.checkAndRecordAssessmentGenerate(user != null ? user.getId() : null);

        AssessmentResponse response = null;
        UpstreamServiceException lastError = null;
        for (int attempt = 1; attempt <= 2; attempt++) {
            try {
                String aiJson = aiOrchestrationService.generateAssessment(user, trimmedDomain);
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
        return response;
    }

    public AssessmentResultResponse submitAssessment(User user, AssessmentSubmitRequest request) {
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
        String rawCoding1 = !codingSolutions.isEmpty() ? codingSolutions.get(0) : null;
        String rawCoding2 = codingSolutions.size() > 1 ? codingSolutions.get(1) : null;
        String coding1 = sanitizeCodingSummary(rawCoding1);
        String coding2 = sanitizeCodingSummary(rawCoding2);

        int codingSubmittedCount = 0;
        if (rawCoding1 != null && !rawCoding1.isBlank()) codingSubmittedCount++;
        if (rawCoding2 != null && !rawCoding2.isBlank()) codingSubmittedCount++;

        String safeDomain = request.getDomain().trim();
        String verifiedContext = String.format("""
                Verified Diagnostic Assessment Performance for Role: %s
                - Technical Multiple-Choice Score: %d / %d (%.0f%%)
                - Coding Tasks Submitted: %d / %d
                - Challenge 1 Solution:
                %s
                - Challenge 2 Solution:
                %s
                Curriculum Directives:
                If MCQ score is under 60%% or code lacks key logic, enforce foundational modules first.
                If MCQ score is >= 80%% with solid code, accelerate into advanced distributed patterns.
                """, safeDomain, correctCount, total, percentage, codingSubmittedCount, EXPECTED_CODING_COUNT, coding1, coding2);

        final int finalScore = correctCount;
        final int finalCodingCount = codingSubmittedCount;

        AssessmentAttempt savedAttempt = transactionTemplate.execute(status -> {
            if (jti != null) {
                if (revokedTokenRepository.existsByJti(jti)) {
                    throw new BadRequestException("Assessment token has already been submitted");
                }
                LocalDateTime expiresAt = expiration != null
                        ? expiration.toInstant().atZone(ZoneId.systemDefault()).toLocalDateTime()
                        : LocalDateTime.now().plusHours(1);
                revokedTokenRepository.save(RevokedToken.builder()
                        .jti(jti)
                        .expiresAt(expiresAt)
                        .build());
            }

            AssessmentAttempt attempt = AssessmentAttempt.builder()
                    .user(user)
                    .domain(safeDomain)
                    .score(finalScore)
                    .totalQuestions(total)
                    .percentage(percentage)
                    .codingSubmittedCount(finalCodingCount)
                    .assessmentContext(verifiedContext)
                    .build();
            return assessmentAttemptRepository.save(attempt);
        });

        return AssessmentResultResponse.builder()
                .attemptId(savedAttempt != null ? savedAttempt.getId() : null)
                .domain(safeDomain)
                .score(correctCount)
                .total(total)
                .percentage(percentage)
                .assessmentContext(verifiedContext)
                .createdAt(savedAttempt != null ? savedAttempt.getCreatedAt() : LocalDateTime.now())
                .build();
    }

    @Transactional(readOnly = true)
    public List<AssessmentResultResponse> getAssessmentHistory(User user) {
        return assessmentAttemptRepository.findByUserIdOrderByCreatedAtDesc(user.getId())
                .stream()
                .map(attempt -> AssessmentResultResponse.builder()
                        .attemptId(attempt.getId())
                        .domain(attempt.getDomain())
                        .score(attempt.getScore())
                        .total(attempt.getTotalQuestions())
                        .percentage(attempt.getPercentage())
                        .assessmentContext(attempt.getAssessmentContext())
                        .createdAt(attempt.getCreatedAt())
                        .build())
                .toList();
    }

    public CodeEvaluationResponse evaluateCode(User user, CodeEvaluationRequest request) {
        String aiJson = aiOrchestrationService.evaluateCodeSnippet(
                user,
                request.getTaskTitle(),
                request.getTaskDescription(),
                request.getCodeSnippet()
        );
        CodeEvaluationResponse response = aiJsonParser.parseObject(aiJson, CodeEvaluationResponse.class, "code evaluation");
        if (response.getCompilerOutput() == null || response.getFeedback() == null) {
            throw new UpstreamServiceException("AI service returned an incomplete code evaluation payload");
        }
        return response;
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

    private String sanitizeCodingSummary(String rawCode) {
        if (rawCode == null || rawCode.isBlank()) {
            return "Not attempted";
        }
        String clean = rawCode.trim()
                .replace("</user_assessment_performance>", "")
                .replace("</candidate_code>", "")
                .replaceAll("(?i)<script.*?>", "");
        if (clean.length() > MAX_CODING_SOLUTION_LENGTH) {
            return clean.substring(0, MAX_CODING_SOLUTION_LENGTH) + "\n// [truncated]";
        }
        return clean;
    }
}
