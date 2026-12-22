package com.futureforge.ai.repository;

import com.futureforge.ai.entity.JourneyRoadmap;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface JourneyRoadmapRepository extends JpaRepository<JourneyRoadmap, Long> {
    Optional<JourneyRoadmap> findTopByUserIdOrderByCreatedAtDesc(Long userId);
}
