package com.futureforge.ai.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RoadmapRequest {

    @NotBlank(message = "Target role is required")
    private String targetRole;

    private String currentSkillLevel;

    @Min(value = 1, message = "Roadmap duration must be at least 1 week")
    @Max(value = 52, message = "Roadmap duration cannot exceed 52 weeks")
    private Integer desiredWeeks;

    private String additionalPreferences;

    private String assessmentContext;
}
