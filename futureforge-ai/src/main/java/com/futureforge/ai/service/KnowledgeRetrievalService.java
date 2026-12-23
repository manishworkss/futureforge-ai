package com.futureforge.ai.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.futureforge.ai.entity.AssessmentAttempt;
import com.futureforge.ai.entity.CareerAnalysis;
import com.futureforge.ai.entity.Roadmap;
import com.futureforge.ai.entity.RoadmapMilestone;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import java.io.InputStream;
import java.util.*;
import java.util.regex.Pattern;

/**
 * Domain-scoped Retrieval-Augmented Generation (RAG) engine for FutureForge AI Mentor.
 * Loads curated platform policies, technical tracks, and non-technical career tracks from
 * classpath `rag/futureforge_knowledge_base.json` once at startup (immutable, thread-safe),
 * merges each authenticated student's live artifacts per request in a fresh local list
 * (zero cross-student leakage), ranks with IDF-weighted lexical scoring + synonyms, and
 * blocks off-topic political/celebrity/trivia queries before calling the LLM.
 */
@Service
@Slf4j
public class KnowledgeRetrievalService {

    public static final String OFF_TOPIC_REFUSAL_MESSAGE =
            "I'm **FutureForge AI Mentor**, FutureForge AI's Career & Educational Skill Mentor. " +
            "I am strictly scoped to technical and non-technical career skills, CS fundamentals, study coaching, roadmaps, gap analyses, interview prep, and FutureForge AI guidance—I cannot answer general-knowledge, political, news, or off-topic questions. " +
            "Ask me about your active roadmap, a concept you want to master, debugging code, or skills you want to build next!";

    private static final String KNOWLEDGE_BASE_PATH = "rag/futureforge_knowledge_base.json";

    private static final Set<String> STOP_WORDS = Set.of(
            "a", "an", "the", "is", "are", "was", "were", "be", "been", "am", "do", "does", "did",
            "what", "who", "where", "when", "why", "how", "which", "whom", "whose", "in", "on", "at",
            "to", "for", "of", "with", "by", "from", "about", "into", "and", "or", "but", "not",
            "can", "could", "would", "should", "will", "you", "your", "me", "my", "i", "we", "our",
            "it", "this", "that", "these", "those", "tell", "give", "explain", "please"
    );

    private static final Pattern NON_ALNUM = Pattern.compile("[^a-z0-9+#./-]+");

    private static final List<String> OFF_TOPIC_INDICATORS = List.of(
            "narendra modi", "modi", "prime minister", "president of", "bjp", "congress", "election",
            "parliament", "politician", "politics", "cm of", "chief minister", "donald trump", "joe biden",
            "virat kohli", "cricket score", "world cup", "ipl", "football match", "bollywood", "hollywood",
            "movie review", "celebrity", "gossip", "recipe", "cook", "astrology", "horoscope",
            "weather forecast", "stock tip", "bitcoin price today", "capital of"
    );

    private static final Set<String> IN_DOMAIN_KEYWORDS = Set.of(
            // Platform & 9-stage Student Learning Journey
            "futureforge", "roadmap", "milestone", "milestones", "assessment", "assessments",
            "baseline", "threshold", "95%", "mastery", "retry", "retries", "unlock", "locked",
            "certification", "certificate", "verify", "verification", "qr", "hmac", "consent",
            "recruiter", "hr", "shortlist", "invitation", "journey", "report", "profile", "analysis",
            "domain", "domains", "mentor", "export", "pdf",
            // Career, pedagogy & study coaching
            "career", "skill", "skills", "resume", "cv", "portfolio", "interview", "internship",
            "job", "salary", "role", "roles", "study", "learn", "learning", "feynman", "recall",
            "spaced", "repetition", "revision", "revise", "exam", "quiz", "mcq", "distractor",
            "tutorial", "capstone", "fresher", "semester", "flashcard",
            "hinglish", "debugging", "refactor", "tdd", "code review", "unit test", "flaky",
            // Technical engineering tracks
            "code", "coding", "program", "programming", "software", "engineer", "engineering", "developer",
            "java", "spring", "python", "javascript", "typescript", "react", "node", "sql", "mysql", "postgres",
            "postgresql", "mongodb", "redis", "kafka", "docker", "kubernetes", "k8s", "aws", "gcp", "azure",
            "linux", "git", "github", "ci", "cd", "cicd", "devops", "sre", "cloud", "terraform", "helm",
            "api", "rest", "graphql", "grpc", "microservice", "microservices", "distributed", "system",
            "architecture", "database", "index", "transaction", "acid", "concurrency", "thread", "async",
            "os", "process", "deadlock", "tcp", "udp", "http", "dns", "tls", "ssl", "cache", "caching",
            "cdn", "sharding", "partitioning", "mvcc", "outbox", "saga", "hashing", "binary", "search",
            "heap", "trie", "dsu", "bfs", "dfs", "dijkstra", "sliding", "window", "prefix", "closure",
            "lcp", "inp", "cls", "nginx", "systemd", "ssh", "rebase", "bisect", "reflog", "semver",
            "algorithm", "algorithms", "dsa", "leetcode", "linked", "tree", "graph", "dp", "complexity",
            "ai", "ml", "llm", "rag", "pytorch", "tensorflow", "fastapi", "lora", "sft", "quantization",
            "embedding", "embeddings", "reranker", "hnsw", "bm25", "idf", "perplexity", "overfitting",
            "leakage", "precision", "bias", "variance",
            "security", "oauth", "oauth2", "jwt", "owasp", "xss", "csrf", "ssrf", "stride", "bcrypt", "argon2",
            "html", "css", "tailwind", "vite", "bug", "debug", "error",
            "exception", "test", "testing", "junit", "vitest", "flyway", "fine-tuning", "jsonl", "dataset",
            "dbt", "airflow", "spark", "parquet", "iceberg",
            // Non-technical career tracks
            "product", "pm", "prd", "rice", "jtbd", "cohort", "pmf", "stakeholder", "agile", "scrum", "strategy",
            "ux", "ui", "design", "figma", "wireframe", "prototype", "usability", "wcag", "accessibility",
            "fitts", "hick", "marketing", "seo", "growth", "funnel", "cro", "cac", "ltv", "ga4", "campaign",
            "spf", "dkim", "dmarc", "finance", "financial", "accounting", "fp&a", "npv", "irr", "raci",
            "business", "analyst", "analytics", "excel", "consulting", "management", "kpi", "metrics",
            // Conversational openers
            "hi", "hello", "hey", "thanks", "thank", "help"
    );

    private static final Map<String, List<String>> DOMAIN_SYNONYMS = Map.ofEntries(
            Map.entry("k8s", List.of("kubernetes", "pods", "containers", "helm")),
            Map.entry("db", List.of("database", "sql", "mysql", "postgresql", "indexing")),
            Map.entry("dsa", List.of("algorithms", "data", "structures", "leetcode", "complexity")),
            Map.entry("ml", List.of("machine", "learning", "pytorch", "model", "ai")),
            Map.entry("rag", List.of("retrieval", "augmented", "generation", "idf", "bm25", "grounding")),
            Map.entry("auth", List.of("oauth2", "jwt", "security", "authentication", "rbac")),
            Map.entry("cert", List.of("certificate", "certification", "qr", "verify", "hmac")),
            Map.entry("hr", List.of("recruiter", "consent", "shortlist", "opportunities")),
            Map.entry("pm", List.of("product", "prd", "rice", "roadmap", "stakeholder")),
            Map.entry("ux", List.of("figma", "usability", "wireframe", "accessibility", "design")),
            Map.entry("study", List.of("active", "recall", "spaced", "repetition", "feynman", "pedagogy")),
            Map.entry("feynman", List.of("active", "recall", "pedagogy", "study", "revision")),
            Map.entry("debugging", List.of("debug", "reproduce", "stack", "trace", "regression", "testing")),
            Map.entry("caching", List.of("cache", "consistent", "hashing", "stampede", "redis")),
            Map.entry("os", List.of("process", "thread", "deadlock", "virtual", "memory", "fundamentals")),
            Map.entry("networking", List.of("tcp", "udp", "http", "tls", "dns", "fundamentals")),
            Map.entry("capstone", List.of("portfolio", "project", "final", "certification", "interview"))
    );

    public record KnowledgeChunk(String source, String title, String content, String referenceUrl) {}

    public record RetrievalResult(boolean offTopic, List<KnowledgeChunk> retrievedChunks) {}

    private static final List<KnowledgeChunk> FALLBACK_CORPUS = List.of(
            new KnowledgeChunk(
                    "FutureForge Platform Docs",
                    "FutureForge AI 9-Stage Student Learning Journey",
                    "FutureForge AI guides students through Profile, Initial 30-mark Baseline Assessment, AI Domain Selection, Personalized Roadmap (95% step mastery), Learning Workspace, Assessments history, Final 3-tier Certification, Skill Report, and consent-based Career Opportunities.",
                    "https://roadmap.sh/"
            )
    );

    private final List<KnowledgeChunk> staticCorpus;
    private final Map<String, Double> idfWeights;

    public KnowledgeRetrievalService() {
        this.staticCorpus = loadStaticCorpus();
        this.idfWeights = computeIdf(this.staticCorpus);
    }

    public int getCorpusSize() {
        return staticCorpus.size();
    }

    public RetrievalResult retrieveForQuery(
            String latestUserQuery,
            String profileContext,
            List<CareerAnalysis> analyses,
            List<Roadmap> roadmaps,
            List<AssessmentAttempt> attempts) {

        if (isOffTopicQuery(latestUserQuery)) {
            return new RetrievalResult(true, List.of());
        }

        // Fresh local list per request ensures strict per-student data isolation
        List<KnowledgeChunk> dynamicCorpus = new ArrayList<>(staticCorpus);
        if (profileContext != null && !profileContext.isBlank() && !profileContext.contains("No profile data")) {
            dynamicCorpus.add(new KnowledgeChunk(
                    "Candidate Profile",
                    "User Skills & Career Goal",
                    profileContext,
                    null
            ));
        }
        if (analyses != null && !analyses.isEmpty()) {
            CareerAnalysis latest = analyses.get(0);
            dynamicCorpus.add(new KnowledgeChunk(
                    "Gap Analysis",
                    "Career Fit Analysis: " + safeStr(latest.getAnalysisInput()),
                    "Fit Score: " + safeStr(latest.getCareerFitScore())
                            + " | Strengths: " + safeStr(latest.getStrengths())
                            + " | Weaknesses: " + safeStr(latest.getWeaknesses())
                            + " | Recommendations: " + safeStr(latest.getRecommendations()),
                    null
            ));
        }
        if (roadmaps != null && !roadmaps.isEmpty()) {
            Roadmap active = roadmaps.get(0);
            List<RoadmapMilestone> milestones = active.getMilestones() != null ? active.getMilestones() : List.of();
            for (RoadmapMilestone m : milestones) {
                dynamicCorpus.add(new KnowledgeChunk(
                        "Active Roadmap",
                        "Week " + m.getWeekNumber() + ": " + safeStr(m.getTitle()),
                        safeStr(m.getDescription()) + " | Resources: " + safeStr(m.getResources()),
                        null
                ));
            }
        }
        if (attempts != null && !attempts.isEmpty()) {
            AssessmentAttempt latestAttempt = attempts.get(0);
            dynamicCorpus.add(new KnowledgeChunk(
                    "Assessment History",
                    "Recent Skill Assessment (" + safeStr(latestAttempt.getDomain()) + ")",
                    String.format("Score: %d/%d (%.0f%%). %s",
                            latestAttempt.getScore(),
                            latestAttempt.getTotalQuestions(),
                            latestAttempt.getPercentage(),
                            safeStr(latestAttempt.getAssessmentContext())),
                    null
            ));
        }

        List<String> queryTokens = expandTokens(tokenize(latestUserQuery));
        if (queryTokens.isEmpty()) {
            return new RetrievalResult(false, staticCorpus.subList(0, Math.min(2, staticCorpus.size())));
        }

        List<ScoredChunk> scored = new ArrayList<>();
        for (KnowledgeChunk chunk : dynamicCorpus) {
            double score = scoreChunk(queryTokens, chunk);
            if (score > 0.0) {
                scored.add(new ScoredChunk(chunk, score));
            }
        }
        scored.sort((a, b) -> Double.compare(b.score(), a.score()));

        List<KnowledgeChunk> topChunks = new ArrayList<>();
        for (int i = 0; i < Math.min(4, scored.size()); i++) {
            topChunks.add(scored.get(i).chunk());
        }
        if (topChunks.isEmpty()) {
            topChunks.add(staticCorpus.get(0));
        }

        return new RetrievalResult(false, topChunks);
    }

    public boolean isOffTopicQuery(String query) {
        if (query == null || query.isBlank()) {
            return false;
        }
        String lower = query.toLowerCase(Locale.ROOT).trim();

        boolean hasInDomainKeyword = false;
        for (String kw : IN_DOMAIN_KEYWORDS) {
            if (containsWordOrPhrase(lower, kw)) {
                hasInDomainKeyword = true;
                break;
            }
        }
        if (hasInDomainKeyword) {
            return false;
        }

        for (String offTopic : OFF_TOPIC_INDICATORS) {
            if (lower.contains(offTopic)) {
                return true;
            }
        }

        // General biographical / geography trivia not matching any career, skill, or platform term
        if ((lower.startsWith("who is ") || lower.startsWith("who was ")
                || lower.startsWith("when was ") || lower.startsWith("where is "))
                && !lower.contains("futureforge")) {
            return true;
        }

        return false;
    }

    public String formatContextBlock(List<KnowledgeChunk> chunks) {
        if (chunks == null || chunks.isEmpty()) {
            return "No additional knowledge chunks retrieved.";
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < chunks.size(); i++) {
            KnowledgeChunk c = chunks.get(i);
            sb.append(String.format("[%d] (%s) %s: %s", i + 1, c.source(), c.title(), c.content()));
            if (c.referenceUrl() != null && !c.referenceUrl().isBlank()) {
                sb.append(" [Ref: ").append(c.referenceUrl()).append("]");
            }
            sb.append("\n");
        }
        return sb.toString();
    }

    private List<KnowledgeChunk> loadStaticCorpus() {
        try {
            ClassPathResource resource = new ClassPathResource(KNOWLEDGE_BASE_PATH);
            if (!resource.exists()) {
                log.warn("Knowledge base resource {} missing; using fallback corpus", KNOWLEDGE_BASE_PATH);
                return FALLBACK_CORPUS;
            }
            ObjectMapper mapper = new ObjectMapper();
            try (InputStream in = resource.getInputStream()) {
                List<KnowledgeChunk> loaded = mapper.readValue(in, new TypeReference<>() {});
                if (loaded != null && !loaded.isEmpty()) {
                    log.info("Loaded {} curated RAG knowledge chunks from {}", loaded.size(), KNOWLEDGE_BASE_PATH);
                    return List.copyOf(loaded);
                }
            }
        } catch (Exception e) {
            log.warn("Failed to load RAG knowledge base {}: {}", KNOWLEDGE_BASE_PATH, e.getMessage());
        }
        return FALLBACK_CORPUS;
    }

    private Map<String, Double> computeIdf(List<KnowledgeChunk> corpus) {
        Map<String, Integer> docFreq = new HashMap<>();
        int n = corpus.size();
        for (KnowledgeChunk chunk : corpus) {
            Set<String> uniqueTokens = new HashSet<>(tokenize(chunk.source() + " " + chunk.title() + " " + chunk.content()));
            for (String token : uniqueTokens) {
                docFreq.merge(token, 1, Integer::sum);
            }
        }
        Map<String, Double> idf = new HashMap<>();
        for (Map.Entry<String, Integer> entry : docFreq.entrySet()) {
            double weight = Math.log(1.0 + (n + 0.5) / (entry.getValue() + 0.5));
            idf.put(entry.getKey(), weight);
        }
        return idf;
    }

    private double scoreChunk(List<String> queryTokens, KnowledgeChunk chunk) {
        String titleLower = chunk.title().toLowerCase(Locale.ROOT);
        String bodyLower = (chunk.source() + " " + chunk.content()).toLowerCase(Locale.ROOT);
        double score = 0.0;
        for (String token : queryTokens) {
            double idf = idfWeights.getOrDefault(token, 1.5);
            if (titleLower.contains(token)) {
                score += 2.6 * idf;
            } else if (bodyLower.contains(token)) {
                score += 1.0 * idf;
            }
        }
        return score;
    }

    private List<String> tokenize(String text) {
        if (text == null || text.isBlank()) {
            return List.of();
        }
        String[] parts = NON_ALNUM.split(text.toLowerCase(Locale.ROOT));
        List<String> tokens = new ArrayList<>();
        for (String part : parts) {
            if (part.length() >= 2 && !STOP_WORDS.contains(part)) {
                tokens.add(part);
            }
        }
        return tokens;
    }

    private List<String> expandTokens(List<String> baseTokens) {
        Set<String> expanded = new LinkedHashSet<>(baseTokens);
        for (String token : baseTokens) {
            List<String> syns = DOMAIN_SYNONYMS.get(token);
            if (syns != null) {
                expanded.addAll(syns);
            }
        }
        return new ArrayList<>(expanded);
    }

    private boolean containsWordOrPhrase(String haystack, String needle) {
        if (needle.contains(" ")) {
            return haystack.contains(needle);
        }
        int idx = haystack.indexOf(needle);
        while (idx >= 0) {
            boolean leftOk = idx == 0 || !Character.isLetterOrDigit(haystack.charAt(idx - 1));
            int end = idx + needle.length();
            boolean rightOk = end >= haystack.length() || !Character.isLetterOrDigit(haystack.charAt(end));
            if (leftOk && rightOk) {
                return true;
            }
            idx = haystack.indexOf(needle, idx + 1);
        }
        return false;
    }

    private String safeStr(String val) {
        return val == null ? "" : val;
    }

    private record ScoredChunk(KnowledgeChunk chunk, double score) {}
}
