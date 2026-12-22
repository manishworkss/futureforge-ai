package com.futureforge.ai.repository;

import com.futureforge.ai.entity.JourneyStepAttempt;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface JourneyStepAttemptRepository extends JpaRepository<JourneyStepAttempt, Long> {
    List<JourneyStepAttempt> findByRoadmapStepIdOrderByAttemptNumberDesc(Long roadmapStepId);
    List<JourneyStepAttempt> findByUserIdOrderBySubmittedAtDesc(Long userId);
    int countByRoadmapStepId(Long roadmapStepId);
}
