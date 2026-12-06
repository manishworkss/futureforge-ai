package com.futureforge.ai.service;

import com.futureforge.ai.exception.TooManyRequestsException;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class AuthRateLimiter {

    private static final long OTP_WINDOW_MS = Duration.ofMinutes(10).toMillis();
    private static final int MAX_OTP_PER_EMAIL = 3;
    private static final int MAX_OTP_PER_IP = 10;

    private static final long LOGIN_WINDOW_MS = Duration.ofMinutes(10).toMillis();
    private static final int MAX_LOGIN_FAILURES = 10;

    private final Map<String, Deque<Long>> otpEmailWindows = new ConcurrentHashMap<>();
    private final Map<String, Deque<Long>> otpIpWindows = new ConcurrentHashMap<>();
    private final Map<String, Deque<Long>> loginFailureWindows = new ConcurrentHashMap<>();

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
    }

    private boolean tryConsume(Map<String, Deque<Long>> store, String key, int maxRequests, long windowMs, long now) {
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

    private void evictExpired(Deque<Long> deque, long cutoff) {
        while (!deque.isEmpty() && deque.peekFirst() < cutoff) {
            deque.pollFirst();
        }
    }

    private String normalize(String val) {
        return val == null || val.isBlank() ? "unknown" : val.trim().toLowerCase();
    }
}
