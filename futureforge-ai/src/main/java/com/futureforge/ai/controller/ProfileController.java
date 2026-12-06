package com.futureforge.ai.controller;

import com.futureforge.ai.dto.request.ProfileRequest;
import com.futureforge.ai.dto.response.ApiResponse;
import com.futureforge.ai.dto.response.ProfileResponse;
import com.futureforge.ai.entity.User;
import com.futureforge.ai.exception.BadRequestException;
import com.futureforge.ai.service.AiOrchestrationService;
import com.futureforge.ai.service.ProfileService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

@RestController
@RequestMapping("/api/profile")
@RequiredArgsConstructor
@Tag(name = "Profile", description = "Profile Management API")
@SecurityRequirement(name = "bearerAuth")
public class ProfileController {

    private static final long MAX_RESUME_BYTES = 5 * 1024 * 1024; // 5 MB
    private static final int MAX_RESUME_TEXT_CHARS = 15_000;

    private final ProfileService profileService;
    private final AiOrchestrationService aiOrchestrationService;

    @GetMapping
    @Operation(summary = "Get current user profile")
    public ResponseEntity<ApiResponse<ProfileResponse>> getProfile(@AuthenticationPrincipal User user) {
        return ResponseEntity.ok(ApiResponse.success(profileService.getProfile(user)));
    }

    @PutMapping
    @Operation(summary = "Create or update user profile")
    public ResponseEntity<ApiResponse<ProfileResponse>> updateProfile(
            @AuthenticationPrincipal User user,
            @Valid @RequestBody ProfileRequest request) {
        return ResponseEntity.ok(ApiResponse.success("Profile updated", profileService.updateProfile(user, request)));
    }

    @PostMapping("/upload-resume")
    @Operation(summary = "Upload resume to extract profile data")
    public ResponseEntity<ApiResponse<String>> uploadResume(
            @AuthenticationPrincipal User user,
            @RequestParam("file") MultipartFile file) {

        if (file == null || file.isEmpty()) {
            throw new BadRequestException("Resume PDF file is required");
        }
        if (file.getSize() > MAX_RESUME_BYTES) {
            throw new BadRequestException("Resume file size must not exceed 5 MB");
        }

        byte[] fileBytes;
        try {
            fileBytes = file.getBytes();
        } catch (IOException e) {
            throw new BadRequestException("Unable to read uploaded file");
        }

        if (fileBytes.length < 5 || !"%PDF-".equals(new String(fileBytes, 0, 5, StandardCharsets.US_ASCII))) {
            throw new BadRequestException("Uploaded file is not a valid PDF document");
        }

        String text;
        try (PDDocument document = Loader.loadPDF(fileBytes)) {
            PDFTextStripper stripper = new PDFTextStripper();
            text = stripper.getText(document);
        } catch (IOException e) {
            throw new BadRequestException("Malformed or encrypted PDF document");
        }

        if (text == null || text.isBlank()) {
            throw new BadRequestException("No readable text found inside the uploaded PDF");
        }
        if (text.length() > MAX_RESUME_TEXT_CHARS) {
            text = text.substring(0, MAX_RESUME_TEXT_CHARS);
        }

        String extractedJson = aiOrchestrationService.parseResumeToProfile(text);
        return ResponseEntity.ok(ApiResponse.success("Resume parsed successfully", extractedJson));
    }
}
