package com.futureforge.ai.repository;

import com.futureforge.ai.entity.RecruiterInterview;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface RecruiterInterviewRepository extends JpaRepository<RecruiterInterview, Long> {
    List<RecruiterInterview> findByRecruiterIdOrderByCreatedAtDesc(Long recruiterId);
    Optional<RecruiterInterview> findByIdAndRecruiterId(Long id, Long recruiterId);
    long countByRecruiterId(Long recruiterId);
}
