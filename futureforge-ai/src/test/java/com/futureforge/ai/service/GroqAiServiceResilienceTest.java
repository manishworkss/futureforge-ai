package com.futureforge.ai.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.futureforge.ai.exception.UpstreamServiceException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.reactive.function.client.ClientResponse;
import org.springframework.web.reactive.function.client.ExchangeFunction;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("GroqAiService Retry, Rate-Limit & Timeout Resilience Suite")
class GroqAiServiceResilienceTest {

    private GroqAiService buildServiceWithMockExchange(ExchangeFunction exchangeFunction) {
        WebClient mockClient = WebClient.builder()
                .exchangeFunction(exchangeFunction)
                .build();
        GroqAiService service = new GroqAiService(mockClient, new ObjectMapper());
        ReflectionTestUtils.setField(service, "model", "openai/gpt-oss-120b");
        ReflectionTestUtils.setField(service, "maxTokens", 512);
        ReflectionTestUtils.setField(service, "temperature", 0.3);
        ReflectionTestUtils.setField(service, "timeoutSeconds", 5);
        ReflectionTestUtils.setField(service, "maxRetries", 2);
        ReflectionTestUtils.setField(service, "retryBackoffMs", 10L);
        return service;
    }

    @Test
    @DisplayName("Retries transient 429 rate-limit response and succeeds on subsequent attempt")
    void retriesOn429AndSucceeds() {
        AtomicInteger attempts = new AtomicInteger(0);
        ExchangeFunction exchange = req -> {
            int attempt = attempts.incrementAndGet();
            if (attempt == 1) {
                return Mono.just(ClientResponse.create(HttpStatus.TOO_MANY_REQUESTS)
                        .header("Content-Type", MediaType.APPLICATION_JSON_VALUE)
                        .body("{\"error\":\"rate_limited\"}")
                        .build());
            }
            return Mono.just(ClientResponse.create(HttpStatus.OK)
                    .header("Content-Type", MediaType.APPLICATION_JSON_VALUE)
                    .body("{\"choices\":[{\"message\":{\"content\":\"{\\\"ok\\\":true}\"}}]}")
                    .build());
        };

        GroqAiService service = buildServiceWithMockExchange(exchange);
        String result = service.chatAsJson("sys", "user");

        assertEquals("{\"ok\":true}", result);
        assertEquals(2, attempts.get());
    }

    @Test
    @DisplayName("Throws typed UpstreamServiceException after exhausting 429 retries")
    void throwsUpstreamServiceExceptionWhen429Exhausted() {
        AtomicInteger attempts = new AtomicInteger(0);
        ExchangeFunction exchange = req -> {
            attempts.incrementAndGet();
            return Mono.just(ClientResponse.create(HttpStatus.TOO_MANY_REQUESTS)
                    .header("Content-Type", MediaType.APPLICATION_JSON_VALUE)
                    .body("{\"error\":\"rate_limited\"}")
                    .build());
        };

        GroqAiService service = buildServiceWithMockExchange(exchange);
        UpstreamServiceException ex = assertThrows(UpstreamServiceException.class,
                () -> service.chat("sys", "user"));

        assertTrue(ex.getMessage().contains("rate-limited"));
        assertEquals(3, attempts.get(), "Expected 1 initial call + 2 retries");
    }

    @Test
    @DisplayName("Recovers via single non-strict JSON fallback when Groq strict json_validate_failed returns HTTP 400")
    void fallsBackWhenStrictJsonValidationReturns400() {
        AtomicInteger attempts = new AtomicInteger(0);
        ExchangeFunction exchange = req -> {
            int attempt = attempts.incrementAndGet();
            if (attempt == 1) {
                return Mono.just(ClientResponse.create(HttpStatus.BAD_REQUEST)
                        .header("Content-Type", MediaType.APPLICATION_JSON_VALUE)
                        .body("{\"error\":{\"code\":\"json_validate_failed\",\"message\":\"Failed to generate JSON.\"}}")
                        .build());
            }
            return Mono.just(ClientResponse.create(HttpStatus.OK)
                    .header("Content-Type", MediaType.APPLICATION_JSON_VALUE)
                    .body("{\"choices\":[{\"message\":{\"content\":\"{\\\"recovered\\\":true}\"}}]}")
                    .build());
        };

        GroqAiService service = buildServiceWithMockExchange(exchange);
        String result = service.chatAsJson("sys", "user");

        assertEquals("{\"recovered\":true}", result);
        assertEquals(2, attempts.get(), "Expected 1 strict attempt + 1 non-strict JSON fallback");
    }
}
