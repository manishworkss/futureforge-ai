package com.futureforge.ai.controller;

import com.futureforge.ai.dto.request.FeedbackRequest;
import com.futureforge.ai.dto.response.ApiResponse;
import com.futureforge.ai.service.FeedbackService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/feedback")
@RequiredArgsConstructor
public class FeedbackController {

    private final FeedbackService feedbackService;

    @PostMapping
    public ResponseEntity<ApiResponse<String>> submitFeedback(@Valid @RequestBody FeedbackRequest request) {
        feedbackService.submitFeedback(request);
        return ResponseEntity.ok(ApiResponse.success("Feedback submitted successfully", null));
    }
}
