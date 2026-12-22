package com.futureforge.ai.service;

import com.futureforge.ai.entity.AssessmentAttempt;
import com.futureforge.ai.entity.CareerAnalysis;
import com.futureforge.ai.entity.Roadmap;
import com.futureforge.ai.entity.RoadmapMilestone;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.regex.Pattern;

/**
 * Lightweight, domain-scoped Retrieval-Augmented Generation (RAG) engine for FutureForge AI.
 * Indexes curated platform documentation, verified engineering tracks, and the candidate's
 * live career artifacts, retrieving top-K relevant context via BM25-weighted lexical scoring
 * while blocking out-of-domain general/political/celebrity queries before LLM generation.
 */
@Service
public class KnowledgeRetrievalService {

    public static final String OFF_TOPIC_REFUSAL_MESSAGE =
            "I'm **FutureForge AI Mentor**, FutureForge AI's Career & Technical Skill Mentor. " +
            "I am strictly scoped to software engineering, technical skills, career roadmaps, gap analyses, coding preparation, and FutureForge AI guidance—I cannot answer general-knowledge, political, news, or off-topic questions. " +
            "Ask me about your active roadmap, system design, debugging code, or skills you want to build next!";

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
            "futureforge", "oracle", "roadmap", "milestone", "assessment", "career", "skill", "skills",
            "domain", "resume", "cv", "portfolio", "interview", "internship", "job", "salary", "mentor",
            "code", "coding", "program", "programming", "software", "engineer", "engineering", "developer",
            "java", "spring", "python", "javascript", "typescript", "react", "node", "sql", "mysql", "postgres",
            "postgresql", "mongodb", "redis", "kafka", "docker", "kubernetes", "k8s", "aws", "gcp", "azure",
            "linux", "git", "github", "ci", "cd", "cicd", "devops", "sre", "cloud", "terraform", "helm",
            "api", "rest", "graphql", "grpc", "microservice", "microservices", "distributed", "system",
            "architecture", "database", "index", "transaction", "acid", "concurrency", "thread", "async",
            "algorithm", "algorithms", "dsa", "leetcode", "linked", "tree", "graph", "dp", "complexity",
            "ai", "ml", "llm", "rag", "pytorch", "tensorflow", "fastapi", "security", "oauth", "oauth2",
            "jwt", "owasp", "xss", "csrf", "html", "css", "tailwind", "vite", "bug", "debug", "error",
            "exception", "test", "testing", "junit", "vitest", "pdf", "export", "profile", "analysis",
            "hi", "hello", "hey", "thanks", "thank", "help"
    );

    private static final Map<String, List<String>> DOMAIN_SYNONYMS = Map.of(
            "k8s", List.of("kubernetes", "pods", "containers", "helm"),
            "db", List.of("database", "sql", "mysql", "postgresql", "indexing"),
            "dsa", List.of("algorithms", "data", "structures", "leetcode", "complexity"),
            "ml", List.of("machine", "learning", "pytorch", "model", "ai"),
            "rag", List.of("retrieval", "augmented", "generation", "vector", "grounding"),
            "auth", List.of("oauth2", "jwt", "security", "authentication")
    );

    public record KnowledgeChunk(String source, String title, String content, String referenceUrl) {}

    public record RetrievalResult(boolean offTopic, List<KnowledgeChunk> retrievedChunks) {}

    private static final List<KnowledgeChunk> STATIC_CORPUS = List.of(
            new KnowledgeChunk(
                    "FutureForge Platform Docs",
                    "FutureForge AI Platform Overview & Core Modules",
                    "FutureForge AI is an enterprise career intelligence and technical skill-building platform. " +
                    "Its core modules are: (1) Neural Profile & PDF Resume Parser to calibrate your skills and goals, " +
                    "(2) Domain Matching to score your fit across engineering tracks without skill hallucination, " +
                    "(3) Career Gap Analysis comparing your current stack against production hiring bars, " +
                    "(4) Diagnostic Skill Assessments (10 calibrated MCQs + 2 coding tasks with an AI virtual compiler), " +
                    "(5) Personalized Multi-Week Roadmaps with tracked milestones and official documentation links, " +
                    "(6) Executive PDF Career Report export, and (7) FutureForge AI Mentor, your grounded AI Technical Mentor.",
                    "https://roadmap.sh/"
            ),
            new KnowledgeChunk(
                    "Curated Curriculum",
                    "Backend & Distributed Systems Engineering Track",
                    "Core competencies: Java 17+, Spring Boot 3, REST/gRPC API contracts, concurrency control, " +
                    "relational schema design & SQL indexing (PostgreSQL/MySQL ACID transactions), Redis distributed caching, " +
                    "Apache Kafka event streaming, OpenTelemetry observability, and JUnit/MockMvc testing.",
                    "https://spring.io/guides"
            ),
            new KnowledgeChunk(
                    "Curated Curriculum",
                    "Cloud, Docker, Kubernetes & DevOps SRE Track",
                    "Core competencies: multi-stage Docker builds, container isolation, Kubernetes workloads (Deployments, " +
                    "Services, Ingress, Probes, Resource Limits, troubleshooting CrashLoopBackOff/OOMKilled), " +
                    "Terraform Infrastructure-as-Code, GitHub Actions CI/CD, and Prometheus/Grafana SLO monitoring.",
                    "https://kubernetes.io/docs/home/"
            ),
            new KnowledgeChunk(
                    "Curated Curriculum",
                    "AI / Machine Learning & RAG Systems Engineering",
                    "Core competencies: Python, PyTorch, scikit-learn evaluation, Retrieval-Augmented Generation (RAG) " +
                    "architectures (document chunking, hybrid BM25/vector retrieval, grounding context injection, " +
                    "citation verification, and prompt-injection defense), FastAPI model serving, and MLOps telemetry.",
                    "https://pytorch.org/docs/stable/index.html"
            ),
            new KnowledgeChunk(
                    "Curated Curriculum",
                    "Full-Stack TypeScript & React Engineering Track",
                    "Core competencies: strict TypeScript, React hooks & state architecture, React Router navigation, " +
                    "Axios single-flight JWT refresh interceptors, accessibility (WCAG AA), Core Web Vitals optimization, " +
                    "and automated testing with Vitest and React Testing Library.",
                    "https://react.dev/learn"
            ),
            new KnowledgeChunk(
                    "Curated Curriculum",
                    "Application Security & Authentication Best Practices",
                    "Core competencies: OWASP Top 10 defenses, salted password/OTP hashing, short-lived JWT access tokens " +
                    "with refresh token rotation and JTI revocation, OAuth2 fragment handling to prevent referrer leakage, " +
                    "rate limiting, and strict server-side input validation.",
                    "https://owasp.org/www-project-top-ten/"
            ),
            new KnowledgeChunk(
                    "Career Coaching Playbook",
                    "Technical Interview, DSA & Code Evaluation Strategy",
                    "For coding interviews and FutureForge skill assessments, submit clean standalone functions focusing on " +
                    "edge cases (empty input, single element, null/duplicates), optimal Big-O time/space complexity, " +
                    "and clear variable naming. Pair DSA mastery with 1-2 production-deployed portfolio systems.",
                    "https://roadmap.sh/computer-science"
            )
    );

    public RetrievalResult retrieveForQuery(
            String latestUserQuery,
            String profileContext,
            List<CareerAnalysis> analyses,
            List<Roadmap> roadmaps,
            List<AssessmentAttempt> attempts) {

        if (isOffTopicQuery(latestUserQuery)) {
            return new RetrievalResult(true, List.of());
        }

        List<KnowledgeChunk> dynamicCorpus = new ArrayList<>(STATIC_CORPUS);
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
            return new RetrievalResult(false, STATIC_CORPUS.subList(0, 2));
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
            topChunks.add(STATIC_CORPUS.get(0));
        }

        return new RetrievalResult(false, topChunks);
    }

    public boolean isOffTopicQuery(String query) {
        if (query == null || query.isBlank()) {
            return false;
        }
        String lower = query.toLowerCase(Locale.ROOT).trim();

        boolean hasTechOrPlatformKeyword = false;
        for (String kw : IN_DOMAIN_KEYWORDS) {
            if (containsWordOrPhrase(lower, kw)) {
                hasTechOrPlatformKeyword = true;
                break;
            }
        }
        if (hasTechOrPlatformKeyword) {
            return false;
        }

        for (String offTopic : OFF_TOPIC_INDICATORS) {
            if (lower.contains(offTopic)) {
                return true;
            }
        }

        // General biographical "who is <person>" / trivia "what is capital of <country>" not matching any tech/platform term
        if ((lower.startsWith("who is ") || lower.startsWith("who was ")
                || lower.startsWith("when was ") || lower.startsWith("where is "))
                && !lower.contains("oracle") && !lower.contains("futureforge")) {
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

    private double scoreChunk(List<String> queryTokens, KnowledgeChunk chunk) {
        String haystack = (chunk.source() + " " + chunk.title() + " " + chunk.content()).toLowerCase(Locale.ROOT);
        String titleLower = chunk.title().toLowerCase(Locale.ROOT);
        double score = 0.0;
        for (String token : queryTokens) {
            if (titleLower.contains(token)) {
                score += 3.0;
            } else if (haystack.contains(token)) {
                score += 1.2;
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
