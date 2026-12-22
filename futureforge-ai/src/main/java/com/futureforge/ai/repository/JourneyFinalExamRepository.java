package com.futureforge.ai.repository;

import com.futureforge.ai.entity.JourneyFinalExam;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface JourneyFinalExamRepository extends JpaRepository<JourneyFinalExam, Long> {
    List<JourneyFinalExam> findByUserIdAndRoadmapId(Long userId, Long roadmapId);
    Optional<JourneyFinalExam> findByUserIdAndRoadmapIdAndTier(Long userId, Long roadmapId, String tier);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select f from JourneyFinalExam f where f.user.id = :userId and f.roadmap.id = :roadmapId and f.tier = :tier")
    Optional<JourneyFinalExam> findByUserIdAndRoadmapIdAndTierForUpdate(
            @Param("userId") Long userId, @Param("roadmapId") Long roadmapId, @Param("tier") String tier);
}
