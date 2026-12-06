package com.futureforge.ai.service;

import com.futureforge.ai.entity.OTPVerification;
import com.futureforge.ai.entity.User;
import com.futureforge.ai.entity.enums.AuthProvider;
import com.futureforge.ai.exception.BadRequestException;
import com.futureforge.ai.exception.TooManyRequestsException;
import com.futureforge.ai.repository.OTPVerificationRepository;
import com.futureforge.ai.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Slf4j
public class OtpService {

    private static final int OTP_COOLDOWN_SECONDS = 60;
    private static final int MAX_FAILED_ATTEMPTS = 5;

    private final OTPVerificationRepository otpRepository;
    private final UserRepository userRepository;
    private final EmailService emailService;
    private AuthRateLimiter authRateLimiter;

    private final SecureRandom secureRandom = new SecureRandom();

    @Autowired(required = false)
    public void setAuthRateLimiter(AuthRateLimiter authRateLimiter) {
        this.authRateLimiter = authRateLimiter;
    }

    @Transactional
    public void generateAndSendOtp(String email) {
        generateAndSendOtp(email, "unknown");
    }

    @Transactional
    public void generateAndSendOtp(String email, String clientIp) {
        String normalizedEmail = normalizeEmail(email);

        // Prevent OTP registration hijacking for any existing LOCAL or GOOGLE account
        userRepository.findByEmail(normalizedEmail).ifPresent(user -> {
            throw new BadRequestException("An account with this email already exists. Please sign in directly.");
        });

        // DB-backed minimum resend cooldown (survives server restarts)
        Optional<OTPVerification> latestOpt = otpRepository.findTopByEmailOrderByCreatedAtDesc(normalizedEmail);
        if (latestOpt.isPresent()) {
            OTPVerification latest = latestOpt.get();
            if (latest.getCreatedAt() != null
                    && latest.getCreatedAt().isAfter(LocalDateTime.now().minusSeconds(OTP_COOLDOWN_SECONDS))) {
                throw new TooManyRequestsException("Please wait 60 seconds before requesting another verification code.");
            }
        }

        if (authRateLimiter != null) {
            authRateLimiter.checkAndRecordOtpRequest(normalizedEmail, clientIp);
        }

        // Remove older OTP records for this email
        otpRepository.deleteByEmail(normalizedEmail);

        String rawOtp = String.format("%06d", secureRandom.nextInt(1_000_000));
        String hashedOtp = hashOtp(normalizedEmail, rawOtp);

        OTPVerification verification = OTPVerification.builder()
                .email(normalizedEmail)
                .otp(hashedOtp)
                .expiresAt(LocalDateTime.now().plusMinutes(5))
                .build();

        otpRepository.save(verification);

        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    emailService.sendOtpEmail(normalizedEmail, rawOtp);
                }
            });
        } else {
            emailService.sendOtpEmail(normalizedEmail, rawOtp);
        }
    }

    @Transactional
    public void generateAndSendPasswordResetOtp(String email, String clientIp) {
        String normalizedEmail = normalizeEmail(email);

        Optional<OTPVerification> latestOpt = otpRepository.findTopByEmailOrderByCreatedAtDesc(normalizedEmail);
        if (latestOpt.isPresent()) {
            OTPVerification latest = latestOpt.get();
            if (latest.getCreatedAt() != null
                    && latest.getCreatedAt().isAfter(LocalDateTime.now().minusSeconds(OTP_COOLDOWN_SECONDS))) {
                throw new TooManyRequestsException("Please wait 60 seconds before requesting another verification code.");
            }
        }

        if (authRateLimiter != null) {
            authRateLimiter.checkAndRecordOtpRequest(normalizedEmail, clientIp);
        }

        Optional<User> userOpt = userRepository.findByEmail(normalizedEmail);
        if (userOpt.isEmpty() || userOpt.get().getProvider() != AuthProvider.LOCAL) {
            // Silent return avoids leaking whether an email or SSO account exists
            return;
        }

        otpRepository.deleteByEmail(normalizedEmail);

        String rawOtp = String.format("%06d", secureRandom.nextInt(1_000_000));
        String hashedOtp = hashOtp(normalizedEmail, rawOtp);

        OTPVerification verification = OTPVerification.builder()
                .email(normalizedEmail)
                .otp(hashedOtp)
                .expiresAt(LocalDateTime.now().plusMinutes(5))
                .build();

        otpRepository.save(verification);

        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    emailService.sendOtpEmail(normalizedEmail, rawOtp);
                }
            });
        } else {
            emailService.sendOtpEmail(normalizedEmail, rawOtp);
        }
    }

    @Transactional
    public boolean validateOtp(String email, String otp) {
        String normalizedEmail = normalizeEmail(email);
        OTPVerification verification = otpRepository.findTopByEmailOrderByCreatedAtDesc(normalizedEmail)
                .orElseThrow(() -> new BadRequestException("No OTP found for this email. Please request a new one."));

        if (verification.getExpiresAt().isBefore(LocalDateTime.now())) {
            otpRepository.delete(verification);
            throw new BadRequestException("OTP has expired. Please request a new one.");
        }

        if (!verifyOtpHash(normalizedEmail, otp, verification.getOtp())) {
            int attempts = verification.getFailedAttempts() + 1;
            verification.setFailedAttempts(attempts);
            if (attempts >= MAX_FAILED_ATTEMPTS) {
                otpRepository.delete(verification);
                throw new BadRequestException("Too many invalid attempts. This OTP has been invalidated for security. Please request a new code.");
            }
            otpRepository.save(verification);
            int remaining = MAX_FAILED_ATTEMPTS - attempts;
            throw new BadRequestException("Invalid OTP. " + remaining + " attempt" + (remaining > 1 ? "s" : "") + " remaining.");
        }

        return true;
    }

    @Transactional
    public void deleteOtp(String email) {
        otpRepository.deleteByEmail(normalizeEmail(email));
    }

    public String hashOtp(String email, String rawOtp) {
        byte[] saltBytes = new byte[16];
        secureRandom.nextBytes(saltBytes);
        String saltHex = HexFormat.of().formatHex(saltBytes);
        String digestHex = sha256Hex(saltHex + ":" + normalizeEmail(email) + ":" + (rawOtp == null ? "" : rawOtp.trim()));
        return saltHex + ":" + digestHex;
    }

    private boolean verifyOtpHash(String normalizedEmail, String rawOtp, String storedValue) {
        if (rawOtp == null || storedValue == null) {
            return false;
        }
        String trimmedOtp = rawOtp.trim();
        int sep = storedValue.indexOf(':');
        if (sep > 0) {
            String saltHex = storedValue.substring(0, sep);
            String expectedDigest = storedValue.substring(sep + 1);
            String actualDigest = sha256Hex(saltHex + ":" + normalizedEmail + ":" + trimmedOtp);
            return MessageDigest.isEqual(
                    expectedDigest.getBytes(StandardCharsets.UTF_8),
                    actualDigest.getBytes(StandardCharsets.UTF_8)
            );
        }
        // Reject unhashed malformed entries defensively
        return false;
    }

    private String sha256Hex(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] hash = md.digest(input.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 algorithm unavailable", e);
        }
    }

    private String normalizeEmail(String email) {
        return email == null ? "" : email.trim().toLowerCase();
    }
}
