package com.futureforge.ai.repository;

import com.futureforge.ai.entity.JourneySelectedDomain;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface JourneySelectedDomainRepository extends JpaRepository<JourneySelectedDomain, Long> {
    Optional<JourneySelectedDomain> findByUserId(Long userId);
}
