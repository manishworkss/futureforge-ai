package com.futureforge.ai.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

@Service
@Slf4j
public class EmailService {

    private final JavaMailSender mailSender;
    private final RestTemplate restTemplate;

    @Value("${spring.mail.username:noreply@futureforge.ai}")
    private String fromEmail;

    @Value("${brevo.api.key:}")
    private String brevoApiKey;

    public EmailService(JavaMailSender mailSender) {
        this.mailSender = mailSender;
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(5_000);
        requestFactory.setReadTimeout(10_000);
        this.restTemplate = new RestTemplate(requestFactory);
    }

    @Async
    public void sendOtpEmail(String to, String otp) {
        String subject = "FutureForge AI - Your Verification Code";
        String text = "Welcome to FutureForge AI!\n\n" +
                "Your verification code is: " + otp + "\n\n" +
                "This code will expire in 5 minutes.\n\n" +
                "If you did not request this code, please ignore this email.";
        dispatchEmail(to, subject, text, "OTP");
    }

    @Async
    public void sendInterviewInvitationEmail(
            String to,
            String studentName,
            String companyName,
            String roleTitle,
            String scheduledAt,
            String interviewMode,
            String message) {
        String safeCompany = (companyName == null || companyName.isBlank()) ? "A verified FutureForge HR partner" : companyName;
        String safeName = (studentName == null || studentName.isBlank()) ? "Candidate" : studentName;
        String subject = "FutureForge AI - Interview Invitation from " + safeCompany;
        StringBuilder body = new StringBuilder()
                .append("Hi ").append(safeName).append(",\n\n")
                .append(safeCompany).append(" has invited you to interview for the role: ").append(roleTitle).append(".\n\n")
                .append("Scheduled Time: ").append(scheduledAt).append("\n")
                .append("Interview Mode: ").append(interviewMode).append("\n");
        if (message != null && !message.isBlank()) {
            body.append("\nMessage from recruiter:\n").append(message).append("\n");
        }
        body.append("\nSign in to your FutureForge AI Student Workspace -> 09 · Career Opportunities to view details.\n\n")
            .append("Best of luck,\nFutureForge AI");
        dispatchEmail(to, subject, body.toString(), "interview invitation");
    }

    private void dispatchEmail(String to, String subject, String text, String label) {
        String maskedEmail = maskEmail(to);
        log.info("Dispatching {} email to {}", label, maskedEmail);

        // Strategy 1: Brevo REST API (HTTPS Port 443 - Bypasses Cloud Firewalls)
        if (brevoApiKey != null && !brevoApiKey.isBlank()) {
            try {
                HttpHeaders headers = new HttpHeaders();
                headers.setContentType(MediaType.APPLICATION_JSON);
                headers.set("api-key", brevoApiKey);

                Map<String, Object> body = new HashMap<>();
                Map<String, String> sender = new HashMap<>();
                sender.put("name", "FutureForge AI");
                sender.put("email", fromEmail);
                body.put("sender", sender);

                Map<String, String> recipient = new HashMap<>();
                recipient.put("email", to);
                body.put("to", Collections.singletonList(recipient));
                body.put("subject", subject);
                body.put("textContent", text);

                HttpEntity<Map<String, Object>> request = new HttpEntity<>(body, headers);
                restTemplate.postForEntity("https://api.brevo.com/v3/smtp/email", request, String.class);
                log.info("{} email sent via Brevo HTTP API to {}", label, maskedEmail);
                return;
            } catch (Exception e) {
                log.error("Brevo API {} delivery failed for {}: {}", label, maskedEmail, e.getMessage());
            }
        }

        // Strategy 2: JavaMail SMTP (Port 587)
        try {
            SimpleMailMessage mailMessage = new SimpleMailMessage();
            mailMessage.setFrom(fromEmail);
            mailMessage.setTo(to);
            mailMessage.setSubject(subject);
            mailMessage.setText(text);

            mailSender.send(mailMessage);
            log.info("{} email sent via SMTP to {}", label, maskedEmail);
        } catch (Exception e) {
            log.error("Failed to deliver {} email to {} via configured mail transports: {}", label, maskedEmail, e.getMessage());
        }
    }

    private String maskEmail(String email) {
        if (email == null || !email.contains("@")) {
            return "***";
        }
        int at = email.indexOf('@');
        if (at <= 1) {
            return "*" + email.substring(at);
        }
        return email.charAt(0) + "***" + email.substring(at);
    }
}
