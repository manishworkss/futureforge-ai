package com.futureforge.ai.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class ProfileRequest {

    private static final String HTTP_URL_PATTERN = "^$|^https?://[\\w\\-.~:/?#\\[\\]@!$&'()*+,;=%]+$";

    @NotNull(message = "Semester is required")
    @Min(value = 1, message = "Semester must be at least 1")
    @Max(value = 16, message = "Semester must not exceed 16")
    private Integer semester;

    @NotBlank(message = "Education is required")
    @Size(max = 150, message = "Education must not exceed 150 characters")
    private String education;

    @Size(max = 50, message = "Maximum 50 skills allowed")
    private List<@Size(max = 80, message = "Skill name must not exceed 80 characters") String> skills;

    @Size(max = 50, message = "Maximum 50 interests allowed")
    private List<@Size(max = 80, message = "Interest must not exceed 80 characters") String> interests;

    @NotBlank(message = "Career goal is required")
    @Size(max = 255, message = "Career goal must not exceed 255 characters")
    private String careerGoal;

    @Size(max = 3000, message = "Bio must not exceed 3000 characters")
    private String bio;

    @Size(max = 255, message = "LinkedIn URL must not exceed 255 characters")
    @Pattern(regexp = HTTP_URL_PATTERN, message = "LinkedIn URL must start with http:// or https://")
    private String linkedinUrl;

    @Size(max = 255, message = "GitHub URL must not exceed 255 characters")
    @Pattern(regexp = HTTP_URL_PATTERN, message = "GitHub URL must start with http:// or https://")
    private String githubUrl;

    @Size(max = 255, message = "LeetCode URL must not exceed 255 characters")
    @Pattern(regexp = HTTP_URL_PATTERN, message = "LeetCode URL must start with http:// or https://")
    private String leetcodeUrl;

    @Size(max = 255, message = "Portfolio URL must not exceed 255 characters")
    @Pattern(regexp = HTTP_URL_PATTERN, message = "Portfolio URL must start with http:// or https://")
    private String portfolioUrl;
}
