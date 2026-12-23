package com.futureforge.ai.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Golden evaluation harness validating FutureForge AI Mentor's RAG knowledge corpus,
 * IDF retrieval precision, non-technical track grounding, policy accuracy, off-topic
 * guardrails, and JSONL fine-tuning dataset integrity.
 */
class KnowledgeRetrievalEvaluationTest {

    private final KnowledgeRetrievalService retriever = new KnowledgeRetrievalService();

    @Test
    void loadsExpandedCuratedKnowledgeBaseFromJson() {
        assertTrue(retriever.getCorpusSize() >= 25, "Expected >=25 curated RAG chunks loaded from JSON");
    }

    @Test
    void blocksOffTopicPoliticalCelebrityAndTriviaQueries() {
        List<String> offTopic = List.of(
                "Who is Narendra Modi?",
                "Tell me today's cricket score in IPL",
                "Who won the election in Delhi?",
                "What is the capital of France?",
                "Give me a pasta recipe to cook tonight",
                "Latest bollywood movie review"
        );
        for (String q : offTopic) {
            var res = retriever.retrieveForQuery(q, "", List.of(), List.of(), List.of());
            assertTrue(res.offTopic(), "Expected off-topic refusal for: " + q);
            assertTrue(res.retrievedChunks().isEmpty());
        }
    }

    @Test
    void retrievesAccurateFutureForgePoliciesAndBothTechAndNonTechTracks() {
        // 1. 95% mastery policy
        var mastery = retriever.retrieveForQuery(
                "Why is Step 2 locked after 80%? What is the 95% mastery retry rule?",
                "", List.of(), List.of(), List.of());
        assertFalse(mastery.offTopic());
        assertTrue(mastery.retrievedChunks().get(0).title().contains("95% Mastery"));

        // 2. Certificate / QR / HMAC verification
        var cert = retriever.retrieveForQuery(
                "How do final certification exams and QR certificate verification work?",
                "", List.of(), List.of(), List.of());
        assertFalse(cert.offTopic());
        assertTrue(cert.retrievedChunks().get(0).title().contains("Final Certification"));

        // 3. Consent-based HR sharing
        var consent = retriever.retrieveForQuery(
                "Can recruiters see my data without HR consent?",
                "", List.of(), List.of(), List.of());
        assertFalse(consent.offTopic());
        assertTrue(consent.retrievedChunks().get(0).title().contains("Consent-Based HR"));

        // 4. Non-technical Product Management track
        var pm = retriever.retrieveForQuery(
                "How should I write a PRD using RICE prioritization for Product Management?",
                "", List.of(), List.of(), List.of());
        assertFalse(pm.offTopic());
        assertTrue(pm.retrievedChunks().get(0).title().contains("Product Management"));

        // 5. Non-technical UI/UX Design track
        var ux = retriever.retrieveForQuery(
                "What Figma design system and WCAG usability checks matter for UX?",
                "", List.of(), List.of(), List.of());
        assertFalse(ux.offTopic());
        assertTrue(ux.retrievedChunks().get(0).title().contains("UI/UX Design"));

        // 6. Technical RAG / ML track
        var rag = retriever.retrieveForQuery(
                "How do I evaluate a RAG pipeline with fine-tuning JSONL datasets?",
                "", List.of(), List.of(), List.of());
        assertFalse(rag.offTopic());
        assertTrue(rag.retrievedChunks().get(0).title().contains("RAG Systems"));

        // 7. Educational Pedagogy (active recall / Feynman / spaced repetition)
        var study = retriever.retrieveForQuery(
                "How can I use active recall, spaced repetition, and the Feynman technique to prepare for a retry?",
                "", List.of(), List.of(), List.of());
        assertFalse(study.offTopic());
        assertTrue(study.retrievedChunks().get(0).title().contains("Effective Study Pedagogy"));

        // 8. System Design & Distributed Reliability
        var sysdesign = retriever.retrieveForQuery(
                "Explain consistent hashing, cache stampede, and the transactional outbox pattern",
                "", List.of(), List.of(), List.of());
        assertFalse(sysdesign.offTopic());
        assertTrue(sysdesign.retrievedChunks().get(0).title().contains("System Design"));

        // 9. CS Fundamentals (deadlock / OS / networking)
        var os = retriever.retrieveForQuery(
                "What are the four Coffman conditions for a deadlock and how do OS threads differ from processes?",
                "", List.of(), List.of(), List.of());
        assertFalse(os.offTopic());
        assertTrue(os.retrievedChunks().get(0).title().contains("CS Fundamentals"));
    }

    @Test
    void curriculumCatalogSupportsNonTechnicalDomains() {
        CuratedCurriculumCatalog catalog = new CuratedCurriculumCatalog();
        String pmPrompt = catalog.getGroundingPromptForRole("Product Manager");
        assertTrue(pmPrompt.contains("Product Management"));
        assertTrue(pmPrompt.contains("https://roadmap.sh/product-manager"));

        String uxPrompt = catalog.getGroundingPromptForRole("UI/UX Designer");
        assertTrue(uxPrompt.contains("UI/UX Design"));
        assertTrue(uxPrompt.contains("https://www.nngroup.com/articles/"));
    }

    @Test
    void fineTuneJsonlDatasetIsValidOpenAiChatFormat() throws Exception {
        ClassPathResource res = new ClassPathResource("rag/futureforge_finetune_dataset.jsonl");
        assertTrue(res.exists());
        ObjectMapper mapper = new ObjectMapper();
        int count = 0;
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(res.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.isBlank()) continue;
                JsonNode obj = mapper.readTree(line);
                JsonNode msgs = obj.get("messages");
                assertNotNull(msgs);
                assertTrue(msgs.isArray() && msgs.size() >= 3);
                assertEquals("system", msgs.get(0).path("role").asText());
                assertEquals("user", msgs.get(1).path("role").asText());
                assertEquals("assistant", msgs.get(2).path("role").asText());
                count++;
            }
        }
        assertTrue(count >= 250, "Expected >=250 valid SFT chat examples in JSONL dataset, got " + count);
    }
}
