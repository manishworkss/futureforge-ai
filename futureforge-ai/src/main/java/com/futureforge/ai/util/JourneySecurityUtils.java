package com.futureforge.ai.util;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.*;

/**
 * Shared utility helpers for the Student Learning Journey:
 * - Token Jaccard semantic-similarity check to block duplicate/reworded assessment questions
 * - Safe external resource URL validation
 * - HMAC-SHA256 certificate signing and unique certificate ID generation
 */
public final class JourneySecurityUtils {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final String CODE_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";

    private static final Set<String> STOP_WORDS = Set.of(
            "the", "a", "an", "is", "are", "was", "were", "in", "on", "of", "to", "for",
            "with", "and", "or", "what", "which", "how", "why", "does", "do", "can", "you",
            "following", "statement", "statements", "best", "most", "correct", "true", "false"
    );

    private JourneySecurityUtils() {}

    public static Set<String> tokenize(String text) {
        if (text == null || text.isBlank()) return Set.of();
        String normalized = text.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9+# ]", " ");
        Set<String> tokens = new HashSet<>();
        for (String t : normalized.split("\\s+")) {
            if (t.length() >= 2 && !STOP_WORDS.contains(t)) {
                tokens.add(t);
            }
        }
        return tokens;
    }

    public static double jaccardSimilarity(String a, String b) {
        Set<String> ta = tokenize(a);
        Set<String> tb = tokenize(b);
        if (ta.isEmpty() || tb.isEmpty()) return 0.0;
        Set<String> intersection = new HashSet<>(ta);
        intersection.retainAll(tb);
        Set<String> union = new HashSet<>(ta);
        union.addAll(tb);
        return (double) intersection.size() / union.size();
    }

    public static boolean isDuplicateQuestion(String candidate, Collection<String> previousQuestions, double threshold) {
        if (candidate == null || candidate.isBlank()) return true;
        for (String prev : previousQuestions) {
            if (jaccardSimilarity(candidate, prev) >= threshold) {
                return true;
            }
        }
        return false;
    }

    public static String sanitizeResourceUrl(String url) {
        if (url == null || url.isBlank()) return null;
        try {
            URI uri = URI.create(url.trim());
            String scheme = uri.getScheme();
            String host = uri.getHost();
            if (scheme == null || host == null) return null;
            if (!"https".equalsIgnoreCase(scheme) && !"http".equalsIgnoreCase(scheme)) return null;
            if (host.contains("example.com") || host.contains("localhost") || host.startsWith("127.")) return null;
            if (!host.contains(".")) return null;
            return uri.toString();
        } catch (Exception e) {
            return null;
        }
    }

    public static String generateCertificateCode(int year) {
        StringBuilder sb = new StringBuilder(16);
        sb.append("FF-").append(year).append('-');
        for (int i = 0; i < 8; i++) {
            sb.append(CODE_CHARS.charAt(RANDOM.nextInt(CODE_CHARS.length())));
        }
        return sb.toString();
    }

    public static String hmacSha256Hex(String payload, String secret) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] raw = mac.doFinal(payload.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(raw.length * 2);
            for (byte b : raw) {
                hex.append(String.format("%02x", b));
            }
            return hex.toString();
        } catch (Exception e) {
            throw new IllegalStateException("Failed to sign certificate payload", e);
        }
    }
}
