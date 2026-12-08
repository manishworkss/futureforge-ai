package com.futureforge.ai.repository;

import com.futureforge.ai.entity.AiInteractionTelemetry;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface AiInteractionTelemetryRepository extends JpaRepository<AiInteractionTelemetry, Long> {

    List<AiInteractionTelemetry> findTop20ByOrderByCreatedAtDesc();

    long countByWorkflowAndSuccess(String workflow, boolean success);

    @Transactional
    @Modifying
    void deleteByCreatedAtBefore(LocalDateTime threshold);
}
