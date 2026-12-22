package com.futureforge.ai.repository;

import com.futureforge.ai.entity.JourneyRoadmapStep;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface JourneyRoadmapStepRepository extends JpaRepository<JourneyRoadmapStep, Long> {
    List<JourneyRoadmapStep> findByRoadmapIdOrderByStepNumberAsc(Long roadmapId);
    Optional<JourneyRoadmapStep> findByIdAndRoadmapUserId(Long id, Long userId);
    Optional<JourneyRoadmapStep> findByRoadmapIdAndStepNumber(Long roadmapId, Integer stepNumber);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from JourneyRoadmapStep s where s.id = :id and s.roadmap.user.id = :userId")
    Optional<JourneyRoadmapStep> findByIdAndRoadmapUserIdForUpdate(@Param("id") Long id, @Param("userId") Long userId);
}
