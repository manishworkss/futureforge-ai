package com.futureforge.ai.service;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles({"test", "local"})
@DisplayName("Live Groq Cloud AI Integration Test")
class LiveGroqAiIntegrationTest {

    @Autowired
    private GroqAiService groqAiService;

    @Value("${groq.api.key:}")
    private String groqApiKey;

    private void requireGroqApiKey() {
        Assumptions.assumeTrue(
                groqApiKey != null && !groqApiKey.isBlank() && !groqApiKey.startsWith("YOUR_") && !"test-key".equals(groqApiKey),
                "Skipping live Groq integration test because GROQ_API_KEY is not configured"
        );
    }

    @Test
    @DisplayName("Should successfully connect to Groq Cloud and generate AI response in real time")
    void testLiveAiChat() {
        requireGroqApiKey();
        String response = groqAiService.chat("You are FutureForge AI Mentor, an elite AI mentor.", "Say 'FutureForge AI is live!'");
        System.out.println(">>> LIVE GROQ AI RESPONSE: " + response);
        assertNotNull(response);
        assertFalse(response.isBlank());
    }

    @Test
    @DisplayName("Should generate valid JSON in JSON mode from Groq Cloud")
    void testLiveAiJsonMode() {
        requireGroqApiKey();
        String jsonResponse = groqAiService.chatAsJson("You are a JSON generator.", "Provide a JSON object with key 'status' equal to 'READY'");
        System.out.println(">>> LIVE GROQ AI JSON: " + jsonResponse);
        assertNotNull(jsonResponse);
        assertTrue(jsonResponse.contains("\"status\""));
    }
}
