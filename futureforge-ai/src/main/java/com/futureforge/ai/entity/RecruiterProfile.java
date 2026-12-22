package com.futureforge.ai.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "recruiter_profiles")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RecruiterProfile {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    private User user;

    @Column(name = "company_name", nullable = false, length = 150)
    @Builder.Default
    private String companyName = "";

    @Column(nullable = false, length = 120)
    @Builder.Default
    private String designation = "";

    @Column(name = "company_website", length = 255)
    @Builder.Default
    private String companyWebsite = "";

    @Column(name = "company_size", length = 50)
    @Builder.Default
    private String companySize = "";

    @Column(length = 120)
    @Builder.Default
    private String location = "";

    @Column(name = "hiring_domains", length = 500)
    @Builder.Default
    private String hiringDomains = "";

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
