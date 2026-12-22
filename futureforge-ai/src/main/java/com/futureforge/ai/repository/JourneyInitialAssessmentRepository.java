package com.futureforge.ai.repository;

import com.futureforge.ai.entity.JourneyInitialAssessment;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface JourneyInitialAssessmentRepository extends JpaRepository<JourneyInitialAssessment, Long> {
    Optional<JourneyInitialAssessment> findByUserId(Long userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from JourneyInitialAssessment a where a.user.id = :userId")
    Optional<JourneyInitialAssessment> findByUserIdForUpdate(@Param("userId") Long userId);
}
