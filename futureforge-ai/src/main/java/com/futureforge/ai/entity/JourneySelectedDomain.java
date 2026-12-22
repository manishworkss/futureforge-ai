package com.futureforge.ai.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "journey_selected_domains")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class JourneySelectedDomain {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    private User user;

    @Column(name = "domain_name", nullable = false, length = 160)
    private String domainName;

    @Column(name = "is_custom", nullable = false)
    @Builder.Default
    private Boolean isCustom = false;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(name = "compatibility_score")
    private Integer compatibilityScore;

    @Column(name = "compatibility_explanation", columnDefinition = "TEXT")
    private String compatibilityExplanation;

    @Column(name = "required_skills_json", columnDefinition = "TEXT")
    private String requiredSkillsJson;

    @Column(name = "matching_skills_json", columnDefinition = "TEXT")
    private String matchingSkillsJson;

    @Column(name = "missing_skills_json", columnDefinition = "TEXT")
    private String missingSkillsJson;

    @Column(name = "career_opportunities_json", columnDefinition = "TEXT")
    private String careerOpportunitiesJson;

    @Column(name = "estimated_duration", length = 80)
    private String estimatedDuration;

    @Column(name = "recommended_start_level", length = 30)
    private String recommendedStartLevel;

    @Column(name = "recommendation_reason", columnDefinition = "TEXT")
    private String recommendationReason;

    @Column(name = "selected_at", nullable = false)
    private LocalDateTime selectedAt;
}
