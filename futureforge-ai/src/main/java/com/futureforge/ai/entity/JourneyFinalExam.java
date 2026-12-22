package com.futureforge.ai.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "journey_final_exams", uniqueConstraints = {
        @UniqueConstraint(columnNames = {"user_id", "roadmap_id", "tier"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class JourneyFinalExam {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "roadmap_id", nullable = false)
    private JourneyRoadmap roadmap;

    @Column(nullable = false, length = 20)
    private String tier;

    @Column(nullable = false, length = 30)
    @Builder.Default
    private String status = "LOCKED";

    @Column(name = "attempts_used", nullable = false)
    @Builder.Default
    private Integer attemptsUsed = 0;

    @Column(name = "max_attempts", nullable = false)
    private Integer maxAttempts;

    @Column(name = "pass_threshold", nullable = false)
    private Integer passThreshold;

    @Column(nullable = false)
    @Builder.Default
    private Boolean passed = false;

    @Column(name = "best_score_pct", nullable = false)
    @Builder.Default
    private Integer bestScorePct = 0;

    @Column(name = "active_questions_json", columnDefinition = "TEXT")
    private String activeQuestionsJson;

    @Column(name = "active_started_at")
    private LocalDateTime activeStartedAt;

    @Column(name = "passed_at")
    private LocalDateTime passedAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    @PreUpdate
    protected void touch() {
        updatedAt = LocalDateTime.now();
    }
}
