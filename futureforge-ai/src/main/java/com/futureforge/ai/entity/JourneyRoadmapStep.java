package com.futureforge.ai.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "journey_roadmap_steps", uniqueConstraints = {
        @UniqueConstraint(columnNames = {"roadmap_id", "step_number"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class JourneyRoadmapStep {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "roadmap_id", nullable = false)
    private JourneyRoadmap roadmap;

    @Column(name = "step_number", nullable = false)
    private Integer stepNumber;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(columnDefinition = "TEXT")
    private String objective;

    @Column(columnDefinition = "TEXT")
    private String prerequisites;

    @Column(name = "expected_outcomes", columnDefinition = "TEXT")
    private String expectedOutcomes;

    @Column(name = "estimated_time", length = 80)
    private String estimatedTime;

    @Column(name = "learning_content_json", columnDefinition = "TEXT")
    private String learningContentJson;

    @Column(name = "practice_json", columnDefinition = "TEXT")
    private String practiceJson;

    @Column(name = "resources_json", columnDefinition = "TEXT")
    private String resourcesJson;

    @Column(nullable = false, length = 30)
    @Builder.Default
    private String status = "LOCKED";

    @Column(name = "best_score_pct")
    @Builder.Default
    private Integer bestScorePct = 0;

    @Column(name = "attempts_count", nullable = false)
    @Builder.Default
    private Integer attemptsCount = 0;

    @Column(name = "active_questions_json", columnDefinition = "TEXT")
    private String activeQuestionsJson;

    @Column(name = "active_started_at")
    private LocalDateTime activeStartedAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;
}
