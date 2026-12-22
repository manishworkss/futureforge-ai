package com.futureforge.ai.repository;

import com.futureforge.ai.entity.JourneyCandidateMatch;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface JourneyCandidateMatchRepository extends JpaRepository<JourneyCandidateMatch, Long> {
    List<JourneyCandidateMatch> findByStudentIdOrderByMatchScoreDesc(Long studentUserId);
    List<JourneyCandidateMatch> findByRecruiterIdOrderByMatchScoreDesc(Long recruiterId);
    Optional<JourneyCandidateMatch> findByStudentIdAndRecruiterId(Long studentUserId, Long recruiterId);
    Optional<JourneyCandidateMatch> findByIdAndRecruiterId(Long id, Long recruiterId);
}
