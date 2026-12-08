package com.futureforge.ai.controller;

import com.futureforge.ai.dto.request.LoginRequest;
import com.futureforge.ai.dto.request.LogoutRequest;
import com.futureforge.ai.dto.request.RefreshTokenRequest;
import com.futureforge.ai.dto.request.ResetPasswordRequest;
import com.futureforge.ai.dto.request.SendOtpRequest;
import com.futureforge.ai.dto.request.VerifyOtpRequest;
import com.futureforge.ai.dto.response.ApiResponse;
import com.futureforge.ai.dto.response.AuthResponse;
import com.futureforge.ai.entity.User;
import com.futureforge.ai.service.AuthService;
import com.futureforge.ai.service.OtpService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
@Tag(name = "Authentication", description = "User registration, login, and session lifecycle")
public class AuthController {

    private final AuthService authService;
    private final OtpService otpService;

    @PostMapping("/send-otp")
    @Operation(summary = "Send OTP to email for registration")
    public ResponseEntity<ApiResponse<Void>> sendOtp(
            @Valid @RequestBody SendOtpRequest request,
            HttpServletRequest servletRequest) {
        otpService.generateAndSendOtp(request.getEmail(), resolveClientIp(servletRequest));
        return ResponseEntity.ok(ApiResponse.success("OTP sent to your email", null));
    }

    @PostMapping("/verify-otp")
    @Operation(summary = "Verify OTP and complete registration")
    public ResponseEntity<ApiResponse<AuthResponse>> verifyOtp(
            @Valid @RequestBody VerifyOtpRequest request,
            HttpServletRequest servletRequest) {
        AuthResponse response = authService.verifyOtpAndRegister(request, resolveClientIp(servletRequest));
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(ApiResponse.success("Registration successful", response));
    }

    @PostMapping("/login")
    @Operation(summary = "Login with email and password")
    public ResponseEntity<ApiResponse<AuthResponse>> login(
            @Valid @RequestBody LoginRequest request,
            HttpServletRequest servletRequest) {
        AuthResponse response = authService.login(request, resolveClientIp(servletRequest));
        return ResponseEntity.ok(ApiResponse.success("Login successful", response));
    }

    @PostMapping("/forgot-password")
    @Operation(summary = "Send password reset OTP if account exists")
    public ResponseEntity<ApiResponse<Void>> forgotPassword(
            @Valid @RequestBody SendOtpRequest request,
            HttpServletRequest servletRequest) {
        otpService.generateAndSendPasswordResetOtp(request.getEmail(), resolveClientIp(servletRequest));
        return ResponseEntity.ok(ApiResponse.success(
                "If an account exists for that email, a password reset code has been sent.", null));
    }

    @PostMapping("/reset-password")
    @Operation(summary = "Reset password using verification OTP and revoke existing sessions")
    public ResponseEntity<ApiResponse<Void>> resetPassword(
            @Valid @RequestBody ResetPasswordRequest request,
            HttpServletRequest servletRequest) {
        authService.resetPassword(request, resolveClientIp(servletRequest));
        return ResponseEntity.ok(ApiResponse.success("Password updated successfully. Please sign in.", null));
    }

    @PostMapping("/refresh")
    @Operation(summary = "Exchange a valid refresh token for a rotated access and refresh token pair")
    public ResponseEntity<ApiResponse<AuthResponse>> refresh(
            @Valid @RequestBody RefreshTokenRequest request,
            HttpServletRequest servletRequest) {
        AuthResponse response = authService.refresh(request, resolveClientIp(servletRequest));
        return ResponseEntity.ok(ApiResponse.success("Token refreshed successfully", response));
    }

    @PostMapping("/logout")
    @Operation(summary = "Revoke the active authentication and optional refresh tokens")
    public ResponseEntity<ApiResponse<Void>> logout(
            @RequestHeader(value = "Authorization", required = false) String authHeader,
            @RequestBody(required = false) LogoutRequest logoutRequest,
            @AuthenticationPrincipal User user,
            HttpServletRequest servletRequest) {
        authService.logout(authHeader, logoutRequest, user, resolveClientIp(servletRequest));
        return ResponseEntity.ok(ApiResponse.success("Logged out successfully", null));
    }

    @GetMapping("/me")
    @Operation(summary = "Get current authenticated user info")
    public ResponseEntity<ApiResponse<AuthResponse.UserResponse>> getCurrentUser(
            @AuthenticationPrincipal User user) {
        AuthResponse.UserResponse response = authService.getCurrentUser(user);
        return ResponseEntity.ok(ApiResponse.success(response));
    }

    private String resolveClientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}
