package com.futureforge.ai.repository;

import com.futureforge.ai.entity.RecruiterJob;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface RecruiterJobRepository extends JpaRepository<RecruiterJob, Long> {
    List<RecruiterJob> findByRecruiterIdOrderByCreatedAtDesc(Long recruiterId);
    Optional<RecruiterJob> findByIdAndRecruiterId(Long id, Long recruiterId);
    long countByRecruiterId(Long recruiterId);
}
