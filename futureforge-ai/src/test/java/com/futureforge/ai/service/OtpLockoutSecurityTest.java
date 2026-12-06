package com.futureforge.ai.service;

import com.futureforge.ai.entity.OTPVerification;
import com.futureforge.ai.exception.BadRequestException;
import com.futureforge.ai.exception.TooManyRequestsException;
import com.futureforge.ai.repository.OTPVerificationRepository;
import com.futureforge.ai.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("OTP Security, Hashing, Cooldown & Lockout Test Suite")
class OtpLockoutSecurityTest {

    @Mock
    private OTPVerificationRepository otpRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private EmailService emailService;

    private OtpService otpService;
    private AuthRateLimiter authRateLimiter;

    private final String email = "student@futureforge.ai";
    private final String validOtp = "123456";

    @BeforeEach
    void setUp() {
        authRateLimiter = new AuthRateLimiter();
        otpService = new OtpService(otpRepository, userRepository, emailService);
        otpService.setAuthRateLimiter(authRateLimiter);
    }

    @Test
    @DisplayName("Should store salted SHA-256 hash instead of plaintext OTP")
    void shouldStoreHashedOtpInsteadOfPlaintext() {
        when(userRepository.findByEmail(email)).thenReturn(Optional.empty());
        when(otpRepository.findTopByEmailOrderByCreatedAtDesc(email)).thenReturn(Optional.empty());

        otpService.generateAndSendOtp(email, "127.0.0.1");

        ArgumentCaptor<OTPVerification> captor = ArgumentCaptor.forClass(OTPVerification.class);
        verify(otpRepository).save(captor.capture());

        String stored = captor.getValue().getOtp();
        assertNotNull(stored);
        assertTrue(stored.contains(":"), "Stored OTP must include salt delimiter");
        assertTrue(stored.length() > 64, "Stored OTP must be salted SHA-256 hex digest");
        assertTrue(stored.matches("^[0-9a-f]{32}:[0-9a-f]{64}$"), "Stored OTP must match salt:sha256 format");
        verify(emailService).sendOtpEmail(eq(email), anyString());
    }

    @Test
    @DisplayName("Should validate successfully on first attempt with correct OTP")
    void shouldValidateCorrectOtp() {
        OTPVerification verification = OTPVerification.builder()
                .id(1L)
                .email(email)
                .otp(otpService.hashOtp(email, validOtp))
                .failedAttempts(0)
                .expiresAt(LocalDateTime.now().plusMinutes(5))
                .build();

        when(otpRepository.findTopByEmailOrderByCreatedAtDesc(email)).thenReturn(Optional.of(verification));

        assertTrue(otpService.validateOtp(email, validOtp));
    }

    @Test
    @DisplayName("Should enforce 60-second resend cooldown with 429 TooManyRequestsException")
    void shouldEnforceCooldown() {
        OTPVerification recent = OTPVerification.builder()
                .id(1L)
                .email(email)
                .otp(otpService.hashOtp(email, validOtp))
                .createdAt(LocalDateTime.now().minusSeconds(10))
                .expiresAt(LocalDateTime.now().plusMinutes(4))
                .build();

        when(userRepository.findByEmail(email)).thenReturn(Optional.empty());
        when(otpRepository.findTopByEmailOrderByCreatedAtDesc(email)).thenReturn(Optional.of(recent));

        assertThrows(TooManyRequestsException.class, () -> otpService.generateAndSendOtp(email, "127.0.0.1"));
        verify(emailService, never()).sendOtpEmail(anyString(), anyString());
    }

    @Test
    @DisplayName("Should track failed attempts and inform candidate of remaining tries")
    void shouldTrackFailedAttempts() {
        OTPVerification verification = OTPVerification.builder()
                .id(1L)
                .email(email)
                .otp(otpService.hashOtp(email, validOtp))
                .failedAttempts(1)
                .expiresAt(LocalDateTime.now().plusMinutes(5))
                .build();

        when(otpRepository.findTopByEmailOrderByCreatedAtDesc(email)).thenReturn(Optional.of(verification));

        BadRequestException ex = assertThrows(BadRequestException.class, () -> {
            otpService.validateOtp(email, "999999");
        });

        assertTrue(ex.getMessage().contains("3 attempts remaining"));
        assertEquals(2, verification.getFailedAttempts());
        verify(otpRepository).save(verification);
    }

    @Test
    @DisplayName("Should lock out candidate and delete OTP record after 5 failed attempts")
    void shouldLockoutAfterFiveFailedAttempts() {
        OTPVerification verification = OTPVerification.builder()
                .id(1L)
                .email(email)
                .otp(otpService.hashOtp(email, validOtp))
                .failedAttempts(4)
                .expiresAt(LocalDateTime.now().plusMinutes(5))
                .build();

        when(otpRepository.findTopByEmailOrderByCreatedAtDesc(email)).thenReturn(Optional.of(verification));

        BadRequestException ex = assertThrows(BadRequestException.class, () -> {
            otpService.validateOtp(email, "000000");
        });

        assertTrue(ex.getMessage().contains("Too many invalid attempts"));
        verify(otpRepository).delete(verification);
    }

    @Test
    @DisplayName("Should reject and delete expired OTPs")
    void shouldRejectExpiredOtp() {
        OTPVerification expiredVerification = OTPVerification.builder()
                .id(1L)
                .email(email)
                .otp(otpService.hashOtp(email, validOtp))
                .failedAttempts(0)
                .expiresAt(LocalDateTime.now().minusMinutes(1))
                .build();

        when(otpRepository.findTopByEmailOrderByCreatedAtDesc(email)).thenReturn(Optional.of(expiredVerification));

        BadRequestException ex = assertThrows(BadRequestException.class, () -> {
            otpService.validateOtp(email, validOtp);
        });

        assertTrue(ex.getMessage().contains("OTP has expired"));
        verify(otpRepository).delete(expiredVerification);
    }
}
