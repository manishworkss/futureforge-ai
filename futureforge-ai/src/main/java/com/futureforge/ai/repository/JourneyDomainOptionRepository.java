package com.futureforge.ai.repository;

import com.futureforge.ai.entity.JourneyDomainOption;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface JourneyDomainOptionRepository extends JpaRepository<JourneyDomainOption, Long> {
    Optional<JourneyDomainOption> findTopByUserIdOrderByCreatedAtDesc(Long userId);
}
