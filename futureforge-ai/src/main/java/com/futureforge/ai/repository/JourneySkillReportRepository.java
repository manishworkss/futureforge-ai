package com.futureforge.ai.repository;

import com.futureforge.ai.entity.JourneySkillReport;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface JourneySkillReportRepository extends JpaRepository<JourneySkillReport, Long> {
    Optional<JourneySkillReport> findTopByUserIdOrderByCreatedAtDesc(Long userId);
    Optional<JourneySkillReport> findByCertificateId(Long certificateId);
}
