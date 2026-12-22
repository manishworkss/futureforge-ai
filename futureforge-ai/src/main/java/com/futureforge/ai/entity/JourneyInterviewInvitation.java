package com.futureforge.ai.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "journey_interview_invitations")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class JourneyInterviewInvitation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "candidate_match_id", nullable = false)
    private JourneyCandidateMatch candidateMatch;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "student_user_id", nullable = false)
    private User student;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "recruiter_id", nullable = false)
    private RecruiterProfile recruiter;

    @Column(name = "role_title", nullable = false, length = 150)
    private String roleTitle;

    @Column(name = "scheduled_at", nullable = false, length = 60)
    private String scheduledAt;

    @Column(name = "interview_mode", nullable = false, length = 80)
    private String interviewMode;

    @Column(length = 500)
    @Builder.Default
    private String message = "";

    @Column(nullable = false, length = 30)
    @Builder.Default
    private String status = "INVITED";

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }
}
