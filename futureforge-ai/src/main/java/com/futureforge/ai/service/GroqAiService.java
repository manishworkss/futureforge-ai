package com.futureforge.ai.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.futureforge.ai.exception.UpstreamServiceException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientRequestException;
import org.springframework.web.reactive.function.client.WebClientResponseException;
import reactor.util.retry.Retry;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeoutException;

@Service
@RequiredArgsConstructor
@Slf4j
public class GroqAiService {

    private final WebClient groqWebClient;
    private final ObjectMapper objectMapper;

    @Value("${groq.api.model}")
    private String model;

    @Value("${groq.api.max-tokens}")
    private int maxTokens = 4096;

    @Value("${groq.api.temperature}")
    private double temperature = 0.7;

    @Value("${groq.api.timeout-seconds:45}")
    private int timeoutSeconds = 45;

    @Value("${groq.api.max-retries:2}")
    private int maxRetries = 2;

    @Value("${groq.api.retry-backoff-ms:750}")
    private long retryBackoffMs = 750L;

    public String chat(String systemPrompt, String userMessage) {
        List<Map<String, String>> messages = new ArrayList<>();
        messages.add(Map.of("role", "system", "content", systemPrompt));
        messages.add(Map.of("role", "user", "content", userMessage));
        return sendRequest(messages, false);
    }

    public String chatAsJson(String systemPrompt, String userMessage) {
        List<Map<String, String>> messages = new ArrayList<>();
        messages.add(Map.of("role", "system", "content", systemPrompt));
        messages.add(Map.of("role", "user", "content", userMessage));
        return sendRequest(messages, true);
    }

    public String chatWithHistory(List<Map<String, String>> messages) {
        return sendRequest(messages, false);
    }

    public String getModelName() {
        return model;
    }

    private String sendRequest(List<Map<String, String>> messages, boolean jsonMode) {
        try {
            Map<String, Object> requestBody = new HashMap<>();
            requestBody.put("model", model);
            requestBody.put("messages", messages);
            requestBody.put("max_tokens", maxTokens);
            requestBody.put("temperature", temperature);

            if (jsonMode) {
                requestBody.put("response_format", Map.of("type", "json_object"));
            }

            String responseBody = groqWebClient.post()
                    .bodyValue(requestBody)
                    .retrieve()
                    .bodyToMono(String.class)
                    .timeout(Duration.ofSeconds(timeoutSeconds))
                    .retryWhen(Retry.backoff(maxRetries, Duration.ofMillis(retryBackoffMs))
                            .maxBackoff(Duration.ofSeconds(8))
                            .jitter(0.35)
                            .filter(this::isRetryable)
                            .onRetryExhaustedThrow((spec, signal) -> signal.failure()))
                    .block();

            if (responseBody == null || responseBody.isBlank()) {
                throw new UpstreamServiceException("Empty response received from AI service");
            }

            JsonNode root = objectMapper.readTree(responseBody);
            JsonNode choices = root.get("choices");

            if (choices != null && choices.isArray() && !choices.isEmpty()) {
                JsonNode message = choices.get(0).get("message");
                if (message != null && message.has("content")) {
                    return message.get("content").asText();
                }
            }

            throw new UpstreamServiceException("AI service returned an unexpected response structure");
        } catch (UpstreamServiceException e) {
            throw e;
        } catch (WebClientResponseException e) {
            int code = e.getStatusCode().value();
            String body = e.getResponseBodyAsString();
            log.error("Groq API HTTP error status={}: {}", code, body);
            if (code == 400 && jsonMode && body != null && body.contains("json_validate_failed")) {
                log.warn("Groq strict json_object validator rejected generation; falling back to single non-strict JSON attempt");
                return sendRequest(messages, false);
            }
            if (code == 429) {
                throw new UpstreamServiceException("AI service is currently rate-limited. Please retry in a few seconds.", e);
            }
            throw new UpstreamServiceException("AI service returned error HTTP " + code, e);
        } catch (Exception e) {
            log.error("Groq API invocation failed: {}", e.getMessage(), e);
            throw new UpstreamServiceException("AI service is temporarily unavailable", e);
        }
    }

    private boolean isRetryable(Throwable throwable) {
        if (throwable instanceof WebClientResponseException ex) {
            int status = ex.getStatusCode().value();
            return status == 429 || status == 502 || status == 503 || status == 504;
        }
        return throwable instanceof WebClientRequestException || throwable instanceof TimeoutException;
    }
}
