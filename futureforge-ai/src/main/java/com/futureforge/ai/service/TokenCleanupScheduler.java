package com.futureforge.ai.service;

import com.futureforge.ai.repository.OTPVerificationRepository;
import com.futureforge.ai.repository.RevokedTokenRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

@Component
@RequiredArgsConstructor
@Slf4j
public class TokenCleanupScheduler {

    private final RevokedTokenRepository revokedTokenRepository;
    private final OTPVerificationRepository otpVerificationRepository;

    @Scheduled(fixedRate = 3_600_000)
    public void purgeExpiredSecurityRecords() {
        LocalDateTime now = LocalDateTime.now();
        revokedTokenRepository.deleteByExpiresAtBefore(now);
        otpVerificationRepository.deleteByExpiresAtBefore(now);
        log.debug("Purged expired revoked tokens and OTP verification records");
    }
}
