package com.futureforge.ai.service;

import com.futureforge.ai.exception.TooManyRequestsException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class AuthRateLimiter {

    private static final long OTP_WINDOW_MS = Duration.ofMinutes(10).toMillis();
    private static final int MAX_OTP_PER_EMAIL = 3;
    private static final int MAX_OTP_PER_IP = 10;

    private static final long LOGIN_WINDOW_MS = Duration.ofMinutes(10).toMillis();
    private static final int MAX_LOGIN_FAILURES = 10;

    private static final long ASSESSMENT_WINDOW_MS = Duration.ofHours(1).toMillis();
    private static final int MAX_ASSESSMENT_PER_USER_PER_HOUR = 10;

    private static final int MAX_TRACKED_KEYS = 50_000;

    private final Map<String, Deque<Long>> otpEmailWindows = new ConcurrentHashMap<>();
    private final Map<String, Deque<Long>> otpIpWindows = new ConcurrentHashMap<>();
    private final Map<String, Deque<Long>> loginFailureWindows = new ConcurrentHashMap<>();
    private final Map<String, Deque<Long>> assessmentUserWindows = new ConcurrentHashMap<>();

    public void checkAndRecordOtpRequest(String email, String clientIp) {
        long now = System.currentTimeMillis();
        String normEmail = normalize(email);
        String normIp = normalize(clientIp);

        if (!tryConsume(otpEmailWindows, normEmail, MAX_OTP_PER_EMAIL, OTP_WINDOW_MS, now)) {
            throw new TooManyRequestsException("Too many verification code requests for this email. Please try again later.");
        }
        if (!"unknown".equals(normIp) && !tryConsume(otpIpWindows, normIp, MAX_OTP_PER_IP, OTP_WINDOW_MS, now)) {
            throw new TooManyRequestsException("Too many verification requests from your network. Please try again later.");
        }
    }

    public void checkAndRecordAssessmentGenerate(Long userId) {
        if (userId == null) {
            return;
        }
        long now = System.currentTimeMillis();
        String key = "user:" + userId;
        if (!tryConsume(assessmentUserWindows, key, MAX_ASSESSMENT_PER_USER_PER_HOUR, ASSESSMENT_WINDOW_MS, now)) {
            throw new TooManyRequestsException("Hourly assessment generation limit reached. Please try again later.");
        }
    }

    public void checkLoginAllowed(String email, String clientIp) {
        long now = System.currentTimeMillis();
        String key = normalize(email) + "|" + normalize(clientIp);
        Deque<Long> deque = loginFailureWindows.get(key);
        if (deque == null) {
            return;
        }
        synchronized (deque) {
            evictExpired(deque, now - LOGIN_WINDOW_MS);
            if (deque.size() >= MAX_LOGIN_FAILURES) {
                throw new TooManyRequestsException("Too many failed login attempts. Please try again in a few minutes.");
            }
        }
    }

    public void recordLoginFailure(String email, String clientIp) {
        long now = System.currentTimeMillis();
        String key = normalize(email) + "|" + normalize(clientIp);
        enforceMapBound(loginFailureWindows, now - LOGIN_WINDOW_MS);
        Deque<Long> deque = loginFailureWindows.computeIfAbsent(key, k -> new ArrayDeque<>());
        synchronized (deque) {
            evictExpired(deque, now - LOGIN_WINDOW_MS);
            deque.addLast(now);
        }
    }

    public void clearLoginFailures(String email, String clientIp) {
        String key = normalize(email) + "|" + normalize(clientIp);
        loginFailureWindows.remove(key);
    }

    public void clearAll() {
        otpEmailWindows.clear();
        otpIpWindows.clear();
        loginFailureWindows.clear();
        assessmentUserWindows.clear();
    }

    @Scheduled(fixedRate = 300_000)
    public void purgeStaleEntries() {
        long now = System.currentTimeMillis();
        pruneStore(otpEmailWindows, now - OTP_WINDOW_MS);
        pruneStore(otpIpWindows, now - OTP_WINDOW_MS);
        pruneStore(loginFailureWindows, now - LOGIN_WINDOW_MS);
        pruneStore(assessmentUserWindows, now - ASSESSMENT_WINDOW_MS);
    }

    private boolean tryConsume(Map<String, Deque<Long>> store, String key, int maxRequests, long windowMs, long now) {
        enforceMapBound(store, now - windowMs);
        Deque<Long> deque = store.computeIfAbsent(key, k -> new ArrayDeque<>());
        synchronized (deque) {
            evictExpired(deque, now - windowMs);
            if (deque.size() >= maxRequests) {
                return false;
            }
            deque.addLast(now);
            return true;
        }
    }

    private void enforceMapBound(Map<String, Deque<Long>> store, long cutoff) {
        if (store.size() >= MAX_TRACKED_KEYS) {
            pruneStore(store, cutoff);
        }
    }

    private void pruneStore(Map<String, Deque<Long>> store, long cutoff) {
        Iterator<Map.Entry<String, Deque<Long>>> it = store.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<String, Deque<Long>> entry = it.next();
            Deque<Long> deque = entry.getValue();
            synchronized (deque) {
                evictExpired(deque, cutoff);
                if (deque.isEmpty()) {
                    it.remove();
                }
            }
        }
    }

    private void evictExpired(Deque<Long> deque, long cutoff) {
        while (!deque.isEmpty() && deque.peekFirst() < cutoff) {
            deque.pollFirst();
        }
    }

    private String normalize(String val) {
        return val == null || val.isBlank() ? "unknown" : val.trim().toLowerCase();
    }
}
