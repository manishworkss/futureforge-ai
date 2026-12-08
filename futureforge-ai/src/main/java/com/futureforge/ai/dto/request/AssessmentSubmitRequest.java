package com.futureforge.ai.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AssessmentSubmitRequest {

    @NotBlank(message = "Domain is required")
    @Size(max = 150, message = "Domain must not exceed 150 characters")
    private String domain;

    @NotBlank(message = "Assessment token is required")
    @Size(max = 4096, message = "Assessment token is invalid")
    private String assessmentToken;

    @NotNull(message = "Answers are required")
    @Size(max = 50, message = "Too many answers supplied")
    private List<Integer> answers;

    @Size(max = 10, message = "Too many coding answers supplied")
    private List<String> codingAnswers;
}

