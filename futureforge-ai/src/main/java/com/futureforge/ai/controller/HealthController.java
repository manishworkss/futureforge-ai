package com.futureforge.ai.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.Map;

@RestController
@RequiredArgsConstructor
@Slf4j
@Tag(name = "Health Check", description = "System health check and uptime monitor endpoints")
public class HealthController {

    private final JdbcTemplate jdbcTemplate;

    @GetMapping(value = {"/", "/health", "/api/health"})
    @Operation(summary = "Health check endpoint verifying application and database connectivity")
    public ResponseEntity<Map<String, Object>> healthCheck() {
        Map<String, Object> response = new HashMap<>();
        response.put("service", "FutureForge AI Backend");
        response.put("timestamp", System.currentTimeMillis());

        try {
            Integer probe = jdbcTemplate.queryForObject("SELECT 1", Integer.class);
            if (probe != null && probe == 1) {
                response.put("status", "UP");
                response.put("database", "UP");
                return ResponseEntity.ok(response);
            }
            response.put("status", "DOWN");
            response.put("database", "DOWN");
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(response);
        } catch (Exception ex) {
            log.warn("Health check database probe failed: {}", ex.getMessage());
            response.put("status", "DOWN");
            response.put("database", "DOWN");
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(response);
        }
    }
}
