package com.futureforge.ai.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "journey_certificates")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class JourneyCertificate {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "roadmap_id", nullable = false, unique = true)
    private JourneyRoadmap roadmap;

    @Column(name = "certificate_code", nullable = false, unique = true, length = 64)
    private String certificateCode;

    @Column(name = "student_name", nullable = false, length = 120)
    private String studentName;

    @Column(name = "domain_name", nullable = false, length = 160)
    private String domainName;

    @Column(name = "certification_title", nullable = false, length = 200)
    private String certificationTitle;

    @Column(name = "achievement_level", nullable = false, length = 40)
    private String achievementLevel;

    @Column(name = "competencies_json", nullable = false, columnDefinition = "TEXT")
    private String competenciesJson;

    @Column(name = "verification_url", nullable = false, length = 255)
    private String verificationUrl;

    @Column(name = "signature_hash", nullable = false, length = 128)
    private String signatureHash;

    @Column(name = "issued_at", nullable = false)
    private LocalDateTime issuedAt;
}
