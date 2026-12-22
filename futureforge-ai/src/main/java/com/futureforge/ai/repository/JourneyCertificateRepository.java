package com.futureforge.ai.repository;

import com.futureforge.ai.entity.JourneyCertificate;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface JourneyCertificateRepository extends JpaRepository<JourneyCertificate, Long> {
    Optional<JourneyCertificate> findTopByUserIdOrderByIssuedAtDesc(Long userId);
    Optional<JourneyCertificate> findByRoadmapId(Long roadmapId);
    Optional<JourneyCertificate> findByCertificateCode(String certificateCode);
}
