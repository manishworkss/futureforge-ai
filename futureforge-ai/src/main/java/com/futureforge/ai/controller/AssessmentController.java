package com.futureforge.ai.controller;

import com.futureforge.ai.dto.request.AssessmentSubmitRequest;
import com.futureforge.ai.dto.request.CodeEvaluationRequest;
import com.futureforge.ai.dto.response.ApiResponse;
import com.futureforge.ai.dto.response.AssessmentResponse;
import com.futureforge.ai.dto.response.AssessmentResultResponse;
import com.futureforge.ai.dto.response.CodeEvaluationResponse;
import com.futureforge.ai.entity.User;
import com.futureforge.ai.service.AssessmentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/assessment")
@RequiredArgsConstructor
@Tag(name = "Assessment", description = "AI Skill Assessment API")
@SecurityRequirement(name = "bearerAuth")
public class AssessmentController {

    private final AssessmentService assessmentService;

    @GetMapping("/generate")
    @Operation(summary = "Generate a skill assessment for a given domain")
    public ResponseEntity<ApiResponse<AssessmentResponse>> generateAssessment(
            @AuthenticationPrincipal User user,
            @RequestParam("domain") String domain) {
        AssessmentResponse response = assessmentService.generateAssessment(user, domain);
        return ResponseEntity.ok(ApiResponse.success(response));
    }

    @PostMapping("/submit")
    @Operation(summary = "Submit assessment answers for server-side grading and persistence")
    public ResponseEntity<ApiResponse<AssessmentResultResponse>> submitAssessment(
            @AuthenticationPrincipal User user,
            @Valid @RequestBody AssessmentSubmitRequest request) {
        AssessmentResultResponse result = assessmentService.submitAssessment(user, request);
        return ResponseEntity.ok(ApiResponse.success(result));
    }

    @GetMapping("/history")
    @Operation(summary = "List past diagnostic assessment attempts for the current user")
    public ResponseEntity<ApiResponse<List<AssessmentResultResponse>>> getAssessmentHistory(
            @AuthenticationPrincipal User user) {
        List<AssessmentResultResponse> history = assessmentService.getAssessmentHistory(user);
        return ResponseEntity.ok(ApiResponse.success(history));
    }

    @PostMapping("/evaluate-code")
    @Operation(summary = "Evaluate a code snippet via the AI virtual compiler")
    public ResponseEntity<ApiResponse<CodeEvaluationResponse>> evaluateCode(
            @AuthenticationPrincipal User user,
            @Valid @RequestBody CodeEvaluationRequest request) {
        CodeEvaluationResponse response = assessmentService.evaluateCode(user, request);
        return ResponseEntity.ok(ApiResponse.success(response));
    }
}
