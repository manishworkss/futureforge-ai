package com.futureforge.ai.service;

import com.futureforge.ai.dto.request.LoginRequest;
import com.futureforge.ai.dto.request.LogoutRequest;
import com.futureforge.ai.dto.request.RefreshTokenRequest;
import com.futureforge.ai.dto.request.ResetPasswordRequest;
import com.futureforge.ai.dto.request.VerifyOtpRequest;
import com.futureforge.ai.dto.response.AuthResponse;
import com.futureforge.ai.entity.AuthAuditLog;
import com.futureforge.ai.entity.RecruiterProfile;
import com.futureforge.ai.entity.RevokedToken;
import com.futureforge.ai.entity.User;
import com.futureforge.ai.entity.UserProfile;
import com.futureforge.ai.entity.enums.AuthProvider;
import com.futureforge.ai.entity.enums.Role;
import com.futureforge.ai.exception.BadRequestException;
import com.futureforge.ai.exception.UnauthorizedException;
import com.futureforge.ai.repository.AuthAuditLogRepository;
import com.futureforge.ai.repository.RecruiterProfileRepository;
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
    private final RecruiterProfileRepository recruiterProfileRepository;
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

        boolean isRecruiter = "RECRUITER".equalsIgnoreCase(request.getPortal());
        Role assignedRole = isRecruiter ? Role.RECRUITER : Role.USER;

        User user = User.builder()
                .fullName(request.getFullName().trim())
                .email(normalizedEmail)
                .passwordHash(passwordEncoder.encode(request.getPassword()))
                .provider(AuthProvider.LOCAL)
                .emailVerified(true)
                .role(assignedRole)
                .isActive(true)
                .tokenVersion(0)
                .build();

        if (!isRecruiter) {
            UserProfile profile = UserProfile.builder()
                    .user(user)
                    .build();
            user.setProfile(profile);
        }

        user = userRepository.save(user);

        if (isRecruiter) {
            recruiterProfileRepository.save(
                    RecruiterProfile.builder()
                            .user(user)
                            .build()
            );
        }

        logAudit(user.getEmail(), isRecruiter ? "RECRUITER_REGISTER_SUCCESS" : "REGISTER_SUCCESS", ipAddress);
        log.info("New {} registered via OTP: {}", assignedRole, user.getEmail());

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
    public AuthResponse refresh(RefreshTokenRequest request, String ipAddress) {
        String refreshToken = request.getRefreshToken() != null ? request.getRefreshToken().trim() : "";
        if (refreshToken.isEmpty()) {
            throw new UnauthorizedException("Invalid or expired refresh token");
        }

        final String jti;
        final String email;
        try {
            jti = jwtService.extractJti(refreshToken);
            email = jwtService.extractUsername(refreshToken);
        } catch (Exception e) {
            throw new UnauthorizedException("Invalid or expired refresh token");
        }

        if (jti != null && revokedTokenRepository.existsByJti(jti)) {
            throw new UnauthorizedException("Refresh token has been revoked");
        }

        User user = userRepository.findByEmail(normalizeEmail(email))
                .orElseThrow(() -> new UnauthorizedException("Invalid or expired refresh token"));

        if (!user.isEnabled() || !user.isAccountNonLocked()) {
            throw new UnauthorizedException("Account is disabled or locked");
        }

        try {
            if (!jwtService.isRefreshTokenValid(refreshToken, user)) {
                throw new UnauthorizedException("Invalid or expired refresh token");
            }
        } catch (UnauthorizedException e) {
            throw e;
        } catch (Exception e) {
            throw new UnauthorizedException("Invalid or expired refresh token");
        }

        // Rotate: revoke consumed refresh token so replay fails cleanly
        revokeJwtIfValid(refreshToken);
        logAudit(user.getEmail(), "TOKEN_REFRESH", ipAddress);
        return buildAuthResponse(user, false);
    }

    @Transactional
    public void logout(String authHeader, User user, String ipAddress) {
        logout(authHeader, null, user, ipAddress);
    }

    @Transactional
    public void logout(String authHeader, LogoutRequest logoutRequest, User user, String ipAddress) {
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            revokeJwtIfValid(authHeader.substring(7).trim());
        }
        if (logoutRequest != null && logoutRequest.getRefreshToken() != null
                && !logoutRequest.getRefreshToken().isBlank()) {
            revokeJwtIfValid(logoutRequest.getRefreshToken().trim());
        }
        if (user != null) {
            logAudit(user.getEmail(), "LOGOUT", ipAddress);
        }
    }

    private void revokeJwtIfValid(String jwt) {
        if (jwt == null || jwt.isEmpty()) {
            return;
        }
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
        String refreshToken = jwtService.generateRefreshToken(user);
        long expiresIn = rememberMe ? 30L * 24 * 60 * 60 * 1000 : jwtService.getAccessTokenExpiration();

        return AuthResponse.builder()
                .token(accessToken)
                .refreshToken(refreshToken)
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
