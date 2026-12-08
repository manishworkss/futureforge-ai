package com.futureforge.ai.service;

import com.futureforge.ai.entity.User;
import com.futureforge.ai.exception.BadRequestException;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;

@Service
public class JwtService {

    private static final int MIN_SECRET_BYTES = 32; // 256-bit HS256 minimum

    @Value("${jwt.secret}")
    private String secretKey;

    @Value("${jwt.access-token-expiration}")
    private long accessTokenExpiration;

    @Value("${jwt.refresh-token-expiration}")
    private long refreshTokenExpiration;

    @PostConstruct
    void validateSigningKey() {
        getSigningKey();
    }

    public String extractUsername(String token) {
        return extractClaim(token, Claims::getSubject);
    }

    public String extractJti(String token) {
        return extractClaim(token, Claims::getId);
    }

    public Date extractExpirationDate(String token) {
        return extractClaim(token, Claims::getExpiration);
    }

    public Integer extractTokenVersion(String token) {
        return extractClaim(token, claims -> claims.get("ver", Integer.class));
    }

    public <T> T extractClaim(String token, Function<Claims, T> claimsResolver) {
        final Claims claims = extractAllClaims(token);
        return claimsResolver.apply(claims);
    }

    public String generateAccessToken(UserDetails userDetails) {
        return generateAccessToken(userDetails, false);
    }

    public String generateAccessToken(UserDetails userDetails, boolean rememberMe) {
        long expiration = rememberMe ? 30L * 24 * 60 * 60 * 1000 : accessTokenExpiration;
        Map<String, Object> claims = new HashMap<>();
        claims.put("type", "ACCESS");
        if (userDetails instanceof User user && user.getTokenVersion() != null) {
            claims.put("ver", user.getTokenVersion());
        }
        return generateToken(claims, userDetails, expiration);
    }

    public String generateRefreshToken(UserDetails userDetails) {
        Map<String, Object> claims = new HashMap<>();
        claims.put("type", "REFRESH");
        if (userDetails instanceof User user && user.getTokenVersion() != null) {
            claims.put("ver", user.getTokenVersion());
        }
        return generateToken(claims, userDetails, refreshTokenExpiration);
    }

    public String generateToken(Map<String, Object> extraClaims, UserDetails userDetails, long expiration) {
        return Jwts.builder()
                .claims(extraClaims)
                .id(UUID.randomUUID().toString())
                .subject(userDetails.getUsername())
                .issuedAt(new Date(System.currentTimeMillis()))
                .expiration(new Date(System.currentTimeMillis() + expiration))
                .signWith(getSigningKey())
                .compact();
    }

    public boolean isRefreshTokenValid(String token, UserDetails userDetails) {
        final Claims claims = extractAllClaims(token);
        if (!"REFRESH".equals(claims.get("type"))) {
            return false;
        }
        return validateCommonClaims(claims, userDetails);
    }

    public boolean isTokenValid(String token, UserDetails userDetails) {
        final Claims claims = extractAllClaims(token);
        final Object tokenType = claims.get("type");
        if ("ASSESSMENT".equals(tokenType) || "REFRESH".equals(tokenType)) {
            return false;
        }
        return validateCommonClaims(claims, userDetails);
    }

    private boolean validateCommonClaims(Claims claims, UserDetails userDetails) {
        final String username = claims.getSubject();
        if (username == null || !username.equals(userDetails.getUsername())) {
            return false;
        }
        if (claims.getExpiration() == null || claims.getExpiration().before(new Date())) {
            return false;
        }
        if (userDetails instanceof User user && user.getTokenVersion() != null) {
            Integer tokenVer = claims.get("ver", Integer.class);
            if (tokenVer != null && !tokenVer.equals(user.getTokenVersion())) {
                return false;
            }
        }
        return true;
    }

    private Claims extractAllClaims(String token) {
        return Jwts.parser()
                .verifyWith(getSigningKey())
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    private SecretKey getSigningKey() {
        if (secretKey == null || secretKey.isBlank()) {
            throw new IllegalStateException("JWT secret key must be configured");
        }
        byte[] keyBytes = secretKey.getBytes(StandardCharsets.UTF_8);
        if (keyBytes.length < MIN_SECRET_BYTES) {
            throw new IllegalStateException("JWT secret key must be at least 256 bits (32 bytes)");
        }
        return Keys.hmacShaKeyFor(keyBytes);
    }

    public long getAccessTokenExpiration() {
        return accessTokenExpiration;
    }

    public long getRefreshTokenExpiration() {
        return refreshTokenExpiration;
    }

    public String generateAssessmentToken(String username, String domain, List<Integer> answerKey) {
        Map<String, Object> claims = new HashMap<>();
        claims.put("domain", domain);
        claims.put("type", "ASSESSMENT");
        claims.put("answers", answerKey);

        return Jwts.builder()
                .claims(claims)
                .id(UUID.randomUUID().toString())
                .subject(username)
                .issuedAt(new Date(System.currentTimeMillis()))
                .expiration(new Date(System.currentTimeMillis() + 3600000)) // 1 hour validity
                .signWith(getSigningKey())
                .compact();
    }

    @SuppressWarnings("unchecked")
    public List<Integer> extractAssessmentAnswers(String token, String expectedUsername, String expectedDomain) {
        Claims claims = extractAllClaims(token);
        if (!"ASSESSMENT".equals(claims.get("type"))) {
            throw new BadRequestException("Invalid assessment token type");
        }
        if (!expectedUsername.equals(claims.getSubject())) {
            throw new BadRequestException("Assessment token does not belong to the current user");
        }
        if (expectedDomain != null && !expectedDomain.equalsIgnoreCase((String) claims.get("domain"))) {
            throw new BadRequestException("Assessment token domain mismatch");
        }
        return (List<Integer>) claims.get("answers");
    }
}
