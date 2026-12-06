package com.futureforge.ai.service;

import com.futureforge.ai.dto.request.LoginRequest;
import com.futureforge.ai.dto.request.ResetPasswordRequest;
import com.futureforge.ai.dto.request.VerifyOtpRequest;
import com.futureforge.ai.dto.response.AuthResponse;
import com.futureforge.ai.entity.AuthAuditLog;
import com.futureforge.ai.entity.RevokedToken;
import com.futureforge.ai.entity.User;
import com.futureforge.ai.entity.UserProfile;
import com.futureforge.ai.entity.enums.AuthProvider;
import com.futureforge.ai.entity.enums.Role;
import com.futureforge.ai.exception.BadRequestException;
import com.futureforge.ai.exception.UnauthorizedException;
import com.futureforge.ai.repository.AuthAuditLogRepository;
import com.futureforge.ai.repository.RevokedTokenRepository;
import com.futureforge.ai.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.ZoneId;
import java.util.Date;

@Service
@RequiredArgsConstructor
@Slf4j
public class AuthService {

    private final UserRepository userRepository;
    private final AuthAuditLogRepository auditLogRepository;
    private final RevokedTokenRepository revokedTokenRepository;
    private final OtpService otpService;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final AuthenticationManager authenticationManager;
    private final AuthRateLimiter authRateLimiter;

    @Transactional
    public AuthResponse verifyOtpAndRegister(VerifyOtpRequest request, String ipAddress) {
        if (!request.getPassword().equals(request.getConfirmPassword())) {
            throw new BadRequestException("Passwords do not match");
        }

        String normalizedEmail = normalizeEmail(request.getEmail());

        // Validate OTP first
        otpService.validateOtp(normalizedEmail, request.getOtp());

        // Prevent overwriting any existing LOCAL or GOOGLE account
        if (userRepository.existsByEmail(normalizedEmail)) {
            throw new BadRequestException("An account with this email already exists.");
        }

        otpService.deleteOtp(normalizedEmail);

        User user = User.builder()
                .fullName(request.getFullName().trim())
                .email(normalizedEmail)
                .passwordHash(passwordEncoder.encode(request.getPassword()))
                .provider(AuthProvider.LOCAL)
                .emailVerified(true)
                .role(Role.USER)
                .isActive(true)
                .tokenVersion(0)
                .build();

        UserProfile profile = UserProfile.builder()
                .user(user)
                .build();
        user.setProfile(profile);

        user = userRepository.save(user);

        logAudit(user.getEmail(), "REGISTER_SUCCESS", ipAddress);
        log.info("New user registered via OTP: {}", user.getEmail());

        return buildAuthResponse(user);
    }

    public AuthResponse login(LoginRequest request, String ipAddress) {
        String normalizedEmail = normalizeEmail(request.getEmail());
        authRateLimiter.checkLoginAllowed(normalizedEmail, ipAddress);

        try {
            authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(
                            normalizedEmail,
                            request.getPassword()
                    )
            );
        } catch (Exception e) {
            authRateLimiter.recordLoginFailure(normalizedEmail, ipAddress);
            logAudit(normalizedEmail, "LOGIN_FAILED", ipAddress);
            throw new UnauthorizedException("Invalid email or password");
        }

        User user = userRepository.findByEmail(normalizedEmail)
                .orElseThrow(() -> new UnauthorizedException("Invalid email or password"));

        authRateLimiter.clearLoginFailures(normalizedEmail, ipAddress);
        logAudit(user.getEmail(), "LOGIN_SUCCESS", ipAddress);
        log.info("User logged in: {}", user.getEmail());

        return buildAuthResponse(user, request.isRememberMe());
    }

    @Transactional
    public void logout(String authHeader, User user, String ipAddress) {
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            String jwt = authHeader.substring(7).trim();
            if (!jwt.isEmpty()) {
                try {
                    String jti = jwtService.extractJti(jwt);
                    Date exp = jwtService.extractExpirationDate(jwt);
                    if (jti != null && !revokedTokenRepository.existsByJti(jti)) {
                        revokedTokenRepository.save(RevokedToken.builder()
                                .jti(jti)
                                .expiresAt(exp.toInstant().atZone(ZoneId.systemDefault()).toLocalDateTime())
                                .build());
                    }
                } catch (Exception ignored) {
                    // Token already invalid/expired
                }
            }
        }
        if (user != null) {
            logAudit(user.getEmail(), "LOGOUT", ipAddress);
        }
    }

    @Transactional
    public void resetPassword(ResetPasswordRequest request, String ipAddress) {
        if (!request.getNewPassword().equals(request.getConfirmPassword())) {
            throw new BadRequestException("Passwords do not match");
        }

        String normalizedEmail = normalizeEmail(request.getEmail());
        otpService.validateOtp(normalizedEmail, request.getOtp());

        User user = userRepository.findByEmail(normalizedEmail)
                .orElseThrow(() -> new BadRequestException("Invalid password reset request"));

        if (user.getProvider() != AuthProvider.LOCAL) {
            throw new BadRequestException("This account uses Google Sign-In. Please continue with Google.");
        }

        otpService.deleteOtp(normalizedEmail);
        user.setPasswordHash(passwordEncoder.encode(request.getNewPassword()));
        user.setTokenVersion((user.getTokenVersion() != null ? user.getTokenVersion() : 0) + 1);
        userRepository.save(user);

        authRateLimiter.clearLoginFailures(normalizedEmail, ipAddress);
        logAudit(user.getEmail(), "PASSWORD_RESET_SUCCESS", ipAddress);
        log.info("Password reset completed and active tokens invalidated for user: {}", user.getEmail());
    }

    public AuthResponse.UserResponse getCurrentUser(User user) {
        if (user == null) {
            throw new UnauthorizedException("Authentication required");
        }
        return AuthResponse.UserResponse.builder()
                .id(user.getId())
                .fullName(user.getFullName())
                .email(user.getEmail())
                .role(user.getRole().name())
                .build();
    }

    public AuthResponse buildAuthResponse(User user) {
        return buildAuthResponse(user, false);
    }

    public AuthResponse buildAuthResponse(User user, boolean rememberMe) {
        String accessToken = jwtService.generateAccessToken(user, rememberMe);
        long expiresIn = rememberMe ? 30L * 24 * 60 * 60 * 1000 : jwtService.getAccessTokenExpiration();

        return AuthResponse.builder()
                .token(accessToken)
                .tokenType("Bearer")
                .expiresIn(expiresIn)
                .user(AuthResponse.UserResponse.builder()
                        .id(user.getId())
                        .fullName(user.getFullName())
                        .email(user.getEmail())
                        .role(user.getRole().name())
                        .build())
                .build();
    }

    private void logAudit(String email, String action, String ipAddress) {
        AuthAuditLog auditLog = AuthAuditLog.builder()
                .userEmail(email)
                .action(action)
                .ipAddress(ipAddress)
                .build();
        auditLogRepository.save(auditLog);
    }

    private String normalizeEmail(String email) {
        return email == null ? "" : email.trim().toLowerCase();
    }
}
