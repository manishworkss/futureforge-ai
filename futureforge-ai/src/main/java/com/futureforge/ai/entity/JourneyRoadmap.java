package com.futureforge.ai.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "journey_roadmaps")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class JourneyRoadmap {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "domain_name", nullable = false, length = 160)
    private String domainName;

    @Column(name = "current_level", nullable = false, length = 30)
    private String currentLevel;

    @Column(name = "target_level", nullable = false, length = 30)
    private String targetLevel;

    @Column(name = "total_steps", nullable = false)
    private Integer totalSteps;

    @Column(name = "estimated_duration", length = 80)
    private String estimatedDuration;

    @Column(name = "skills_to_acquire_json", columnDefinition = "TEXT")
    private String skillsToAcquireJson;

    @Column(name = "final_objectives_json", columnDefinition = "TEXT")
    private String finalObjectivesJson;

    @Column(nullable = false, length = 30)
    @Builder.Default
    private String status = "ACTIVE";

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
