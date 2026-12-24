package com.futureforge.ai.repository;

import com.futureforge.ai.entity.JourneyStudentConsent;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface JourneyStudentConsentRepository extends JpaRepository<JourneyStudentConsent, Long> {
    Optional<JourneyStudentConsent> findByUserId(Long userId);
    List<JourneyStudentConsent> findByShareWithHrTrue();
}
