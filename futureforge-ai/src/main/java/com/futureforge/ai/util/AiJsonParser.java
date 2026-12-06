package com.futureforge.ai.util;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.futureforge.ai.exception.UpstreamServiceException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

@Component
@RequiredArgsConstructor
public class AiJsonParser {

    private final ObjectMapper objectMapper;

    public String extractJsonObject(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new UpstreamServiceException("AI service returned an empty response");
        }
        String trimmed = raw.trim();
        if (trimmed.contains("```json")) {
            int start = trimmed.indexOf("```json") + 7;
            int end = trimmed.indexOf("```", start);
            if (end > start) {
                trimmed = trimmed.substring(start, end).trim();
            }
        } else if (trimmed.contains("```")) {
            int start = trimmed.indexOf("```") + 3;
            int end = trimmed.indexOf("```", start);
            if (end > start) {
                trimmed = trimmed.substring(start, end).trim();
            }
        }

        int braceStart = trimmed.indexOf('{');
        int braceEnd = trimmed.lastIndexOf('}');
        if (braceStart >= 0 && braceEnd > braceStart) {
            return trimmed.substring(braceStart, braceEnd + 1);
        }
        return trimmed;
    }

    public <T> T parseObject(String raw, Class<T> targetType, String contextLabel) {
        String json = extractJsonObject(raw);
        try {
            return objectMapper.readValue(json, targetType);
        } catch (JsonProcessingException e) {
            throw new UpstreamServiceException("AI service returned an invalid " + contextLabel + " JSON structure", e);
        }
    }

    public JsonNode parseTree(String raw, String contextLabel) {
        String json = extractJsonObject(raw);
        try {
            return objectMapper.readTree(json);
        } catch (JsonProcessingException e) {
            throw new UpstreamServiceException("AI service returned an invalid " + contextLabel + " JSON structure", e);
        }
    }

    public List<String> parseStringList(String raw) {
        if (raw == null || raw.isBlank()) {
            return List.of();
        }
        String trimmed = raw.trim();
        if (trimmed.startsWith("[")) {
            try {
                List<String> parsed = objectMapper.readValue(trimmed, new TypeReference<>() {});
                return parsed.stream()
                        .filter(s -> s != null && !s.isBlank())
                        .map(String::trim)
                        .toList();
            } catch (JsonProcessingException ignored) {
                // Fall through to delimiter parsing
            }
        }
        List<String> lines = new ArrayList<>();
        for (String line : trimmed.split("\\r?\\n")) {
            String cleaned = line.trim().replaceFirst("^[-*•]\\s*", "");
            if (!cleaned.isBlank()) {
                lines.add(cleaned);
            }
        }
        return lines;
    }
}
