package com.futureforge.ai.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "journey_step_attempts")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class JourneyStepAttempt {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "roadmap_step_id", nullable = false)
    private JourneyRoadmapStep roadmapStep;

    @Column(name = "attempt_number", nullable = false)
    private Integer attemptNumber;

    @Column(name = "difficulty_level", nullable = false, length = 30)
    private String difficultyLevel;

    @Column(name = "questions_json", nullable = false, columnDefinition = "TEXT")
    private String questionsJson;

    @Column(name = "answers_json", columnDefinition = "TEXT")
    private String answersJson;

    @Column(name = "score_pct", nullable = false)
    private Integer scorePct;

    @Column(nullable = false)
    private Boolean passed;

    @Column(name = "time_taken_seconds", nullable = false)
    @Builder.Default
    private Integer timeTakenSeconds = 0;

    @Column(name = "weak_areas_json", columnDefinition = "TEXT")
    private String weakAreasJson;

    @Column(name = "ai_feedback", columnDefinition = "TEXT")
    private String aiFeedback;

    @Column(name = "revision_recommendations_json", columnDefinition = "TEXT")
    private String revisionRecommendationsJson;

    @Column(name = "submitted_at", nullable = false)
    private LocalDateTime submittedAt;
}
