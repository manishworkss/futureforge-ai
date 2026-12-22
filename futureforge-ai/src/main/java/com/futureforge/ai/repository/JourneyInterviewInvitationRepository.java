package com.futureforge.ai.repository;

import com.futureforge.ai.entity.JourneyInterviewInvitation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface JourneyInterviewInvitationRepository extends JpaRepository<JourneyInterviewInvitation, Long> {
    List<JourneyInterviewInvitation> findByStudentIdOrderByCreatedAtDesc(Long studentUserId);
    List<JourneyInterviewInvitation> findByRecruiterIdOrderByCreatedAtDesc(Long recruiterId);
}
