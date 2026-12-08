package com.futureforge.ai.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AssessmentResultResponse {
    private Long attemptId;
    private String domain;
    private int score;
    private int total;
    private double percentage;
    private String assessmentContext;
    private LocalDateTime createdAt;
}

