package com.futureforge.ai.repository;

import com.futureforge.ai.entity.JourneyFinalExamAttempt;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface JourneyFinalExamAttemptRepository extends JpaRepository<JourneyFinalExamAttempt, Long> {
    List<JourneyFinalExamAttempt> findByFinalExamIdOrderByAttemptNumberDesc(Long finalExamId);
    List<JourneyFinalExamAttempt> findByUserIdOrderBySubmittedAtDesc(Long userId);
}
