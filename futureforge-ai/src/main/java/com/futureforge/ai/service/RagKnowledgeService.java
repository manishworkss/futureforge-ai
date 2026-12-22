package com.futureforge.ai.service;

import com.futureforge.ai.entity.AssessmentAttempt;
import com.futureforge.ai.entity.CareerAnalysis;
import com.futureforge.ai.entity.Roadmap;
import com.futureforge.ai.entity.RoadmapMilestone;
import com.futureforge.ai.entity.User;
import com.futureforge.ai.repository.AssessmentAttemptRepository;
import com.futureforge.ai.repository.CareerAnalysisRepository;
import com.futureforge.ai.repository.RoadmapRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Lightweight Retrieval-Augmented Generation (RAG) engine and domain-scope guardrail for Oracle.
 * Indexes FutureForge AI platform documentation, curated engineering curricula, and the user's
 * persisted career artifacts (profile, gap analyses, roadmaps, and assessment attempts) using
 * IDF-weighted lexical scoring, while blocking off-topic non-career/non-technical queries.
 */
@Service
public class RagKnowledgeService {

    public static final String OFF_TOPIC_REFUSAL =
            "I'm **FutureForge AI Mentor**, your technical mentor and career architect at **FutureForge AI**. "
                    + "I only assist with software engineering, technical skills, coding challenges, system design, "
                    + "interview preparation, career roadmaps, and FutureForge AI workflows.\n\n"
                    + "Ask me how to bridge a skill gap, debug code, plan a learning roadmap, or prepare for engineering interviews!";

    private static final Pattern TOKEN_PATTERN = Pattern.compile("[a-z0-9+#.]{2,}");

    private static final Set<String> STOPWORDS = Set.of(
            "the", "is", "are", "was", "were", "am", "be", "been", "being",
            "who", "what", "where", "when", "why", "how", "which", "whom",
            "can", "could", "would", "should", "will", "shall", "may", "might",
            "do", "does", "did", "have", "has", "had", "for", "with", "from",
            "about", "into", "through", "during", "before", "after", "above",
            "below", "between", "and", "or", "but", "not", "this", "that",
            "these", "those", "you", "your", "yours", "ur", "me", "my", "mine",
            "we", "our", "they", "their", "them", "he", "she", "it", "its",
            "tell", "give", "show", "explain", "please", "know", "want", "need"
    );

    private static final Set<String> GREETING_OR_META_PHRASES = Set.of(
            "hi", "hello", "hey", "hii", "hola", "namaste", "good morning", "good evening",
            "good afternoon", "thanks", "thank you", "thx", "who are you", "what is your name",
            "what is ur name", "whats your name", "what can you do", "help", "how can you help"
    );

    private static final Set<String> TECHNICAL_OR_CAREER_TERMS = Set.of(
            "futureforge", "oracle", "career", "skill", "skills", "roadmap", "milestone",
            "assessment", "quiz", "mcq", "coding", "code", "debug", "bug", "error",
            "exception", "stacktrace", "algorithm", "dsa", "leetcode", "interview", "resume",
            "cv", "portfolio", "github", "linkedin", "job", "role", "engineer", "developer",
            "software", "backend", "frontend", "fullstack", "full-stack", "cloud", "devops",
            "sre", "platform", "security", "cybersecurity", "appsec", "data", "analytics",
            "ai", "ml", "rag", "llm", "langchain", "vector", "embedding", "prompt", "python",
            "java", "spring", "springboot", "react", "typescript", "javascript", "node", "sql",
            "mysql", "postgres", "postgresql", "database", "db", "schema", "flyway", "redis",
            "kafka", "docker", "kubernetes", "k8s", "terraform", "aws", "gcp", "azure",
            "linux", "git", "ci", "cd", "cicd", "api", "rest", "graphql", "grpc", "http",
            "jwt", "oauth", "oauth2", "auth", "microservice", "microservices", "concurrency",
            "multithreading", "async", "system", "design", "architecture", "scalability",
            "latency", "cache", "caching", "testing", "unit", "integration", "vitest",
            "junit", "pytest", "profile", "domain", "gap", "analysis", "export", "pdf",
            "learn", "learning", "study", "project", "mentor", "tech", "stack", "compiler",
            "complexity", "big-o", "linked", "list", "tree", "graph", "dp", "dynamic",
            "html", "css", "tailwind", "vite", "maven", "gradle", "c++", "cpp", "golang", "rust"
    );

    private static final Set<String> FOLLOW_UP_TERMS = Set.of(
            "why", "how", "example", "examples", "detail", "details", "clarify",
            "elaborate", "more", "next", "step", "steps", "that", "this", "it", "same"
    );

    public record KnowledgeChunk(
            String id,
            String source,
            String title,
            String content,
            Set<String> tokens
    ) {}

    public record RetrievalResult(
            boolean inDomain,
            boolean greetingOrMeta,
            double topScore,
            List<KnowledgeChunk> chunks
    ) {
        public String formatContextBlock() {
            if (chunks.isEmpty()) {
                return "No additional external knowledge chunks matched; rely strictly on candidate profile, gap analysis, and active roadmap.";
            }
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < chunks.size(); i++) {
                KnowledgeChunk chunk = chunks.get(i);
                sb.append(String.format("[%d] (%s) %s: %s\n",
                        i + 1, chunk.source(), chunk.title(), chunk.content()));
            }
            return sb.toString().trim();
        }
    }

    private final List<KnowledgeChunk> staticCorpus;
    private final Map<String, Double> idfWeights;
    private final CareerAnalysisRepository careerAnalysisRepository;
    private final RoadmapRepository roadmapRepository;
    private final AssessmentAttemptRepository assessmentAttemptRepository;

    @Autowired
    public RagKnowledgeService(
            @Autowired(required = false) CareerAnalysisRepository careerAnalysisRepository,
            @Autowired(required = false) RoadmapRepository roadmapRepository,
            @Autowired(required = false) AssessmentAttemptRepository assessmentAttemptRepository) {
        this.careerAnalysisRepository = careerAnalysisRepository;
        this.roadmapRepository = roadmapRepository;
        this.assessmentAttemptRepository = assessmentAttemptRepository;
        this.staticCorpus = buildStaticCorpus();
        this.idfWeights = computeIdf(this.staticCorpus);
    }

    public RagKnowledgeService() {
        this(null, null, null);
    }

    public RetrievalResult retrieve(User user, String rawQuery, boolean hasPriorTechnicalTurns, int topK) {
        String normalized = rawQuery == null ? "" : rawQuery.trim().toLowerCase(Locale.ROOT);
        if (normalized.isEmpty()) {
            return new RetrievalResult(false, false, 0.0, List.of());
        }

        if (isGreetingOrMeta(normalized)) {
            List<KnowledgeChunk> platformIntro = staticCorpus.stream()
                    .filter(c -> c.id().startsWith("platform-"))
                    .limit(2)
                    .toList();
            return new RetrievalResult(true, true, 1.0, platformIntro);
        }

        Set<String> queryTokens = tokenize(normalized);
        if (queryTokens.isEmpty()) {
            return new RetrievalResult(false, false, 0.0, List.of());
        }

        List<KnowledgeChunk> allChunks = new ArrayList<>(staticCorpus);
        allChunks.addAll(buildUserContextChunks(user));

        record ScoredChunk(KnowledgeChunk chunk, double score, int matchCount) {}
        List<ScoredChunk> scored = new ArrayList<>();

        for (KnowledgeChunk chunk : allChunks) {
            double score = 0.0;
            int matches = 0;
            String titleLower = chunk.title().toLowerCase(Locale.ROOT);
            for (String token : queryTokens) {
                if (chunk.tokens().contains(token)) {
                    matches++;
                    double idf = idfWeights.getOrDefault(token, 2.2);
                    double titleBoost = titleLower.contains(token) ? 1.5 : 1.0;
                    score += idf * titleBoost;
                }
            }
            if (matches > 0) {
                scored.add(new ScoredChunk(chunk, score, matches));
            }
        }

        scored.sort(Comparator.comparingDouble(ScoredChunk::score).reversed());
        List<KnowledgeChunk> topChunks = scored.stream()
                .limit(Math.max(1, topK))
                .map(ScoredChunk::chunk)
                .toList();

        double topScore = scored.isEmpty() ? 0.0 : scored.get(0).score();
        boolean hasDomainKeyword = queryTokens.stream().anyMatch(TECHNICAL_OR_CAREER_TERMS::contains);
        boolean isShortFollowUp = hasPriorTechnicalTurns
                && queryTokens.size() <= 4
                && queryTokens.stream().anyMatch(FOLLOW_UP_TERMS::contains);

        boolean inDomain = hasDomainKeyword || topScore >= 2.0 || isShortFollowUp;
        return new RetrievalResult(inDomain, false, topScore, topChunks);
    }

    private boolean isGreetingOrMeta(String normalized) {
        String stripped = normalized.replaceAll("[?!.,]+$", "").trim();
        if (GREETING_OR_META_PHRASES.contains(stripped)) {
            return true;
        }
        return stripped.startsWith("hi ") || stripped.startsWith("hello ") || stripped.startsWith("hey ");
    }

    private List<KnowledgeChunk> buildUserContextChunks(User user) {
        if (user == null || user.getId() == null) {
            return List.of();
        }
        List<KnowledgeChunk> userChunks = new ArrayList<>();

        if (careerAnalysisRepository != null) {
            List<CareerAnalysis> analyses = careerAnalysisRepository.findByUserIdOrderByCreatedAtDesc(user.getId());
            if (!analyses.isEmpty()) {
                CareerAnalysis latest = analyses.get(0);
                String text = "Target: " + safe(latest.getAnalysisInput())
                        + " Fit: " + safe(latest.getCareerFitScore())
                        + " Strengths: " + safe(latest.getStrengths())
                        + " Weaknesses: " + safe(latest.getWeaknesses())
                        + " Recommendations: " + safe(latest.getRecommendations());
                userChunks.add(chunk("user-analysis-" + latest.getId(), "Candidate Gap Analysis",
                        "Latest Gap Analysis (" + safe(latest.getAnalysisInput()) + ")", text));
            }
        }

        if (roadmapRepository != null) {
            List<Roadmap> roadmaps = roadmapRepository.findByUserIdOrderByCreatedAtDesc(user.getId());
            if (!roadmaps.isEmpty()) {
                Roadmap active = roadmaps.get(0);
                List<RoadmapMilestone> milestones = active.getMilestones() != null ? active.getMilestones() : List.of();
                StringBuilder msText = new StringBuilder("Roadmap for " + safe(active.getTargetRole()) + ": ");
                for (RoadmapMilestone m : milestones) {
                    msText.append("Week ").append(m.getWeekNumber()).append(" ")
                            .append(safe(m.getTitle())).append(" (")
                            .append(Boolean.TRUE.equals(m.getIsCompleted()) ? "completed" : "pending")
                            .append("); ");
                }
                userChunks.add(chunk("user-roadmap-" + active.getId(), "Candidate Active Roadmap",
                        "Active Roadmap: " + safe(active.getTargetRole()), msText.toString()));
            }
        }

        if (assessmentAttemptRepository != null) {
            List<AssessmentAttempt> attempts = assessmentAttemptRepository.findByUserIdOrderByCreatedAtDesc(user.getId());
            if (!attempts.isEmpty()) {
                AssessmentAttempt latest = attempts.get(0);
                String text = String.format("Domain: %s | MCQ Score: %d/%d (%.0f%%) | Coding submitted: %d/2",
                        latest.getDomain(), latest.getScore(), latest.getTotalQuestions(),
                        latest.getPercentage(), latest.getCodingSubmittedCount());
                userChunks.add(chunk("user-assessment-" + latest.getId(), "Candidate Assessment",
                        "Latest Skill Assessment (" + latest.getDomain() + ")", text));
            }
        }

        return userChunks;
    }

    private static List<KnowledgeChunk> buildStaticCorpus() {
        return List.of(
                chunk("platform-overview", "FutureForge AI Knowledge Base", "What FutureForge AI Is",
                        "FutureForge AI is an enterprise skill-enhancement and career intelligence platform. "
                                + "It helps engineers calibrate their technical profile and resume, discover AI-matched tech domains, "
                                + "run structured career gap analyses, pass 10-MCQ plus 2-coding diagnostic skill assessments with a virtual compiler, "
                                + "follow week-by-week learning roadmaps with milestone tracking, export PDF career reports, and practice with FutureForge AI Mentor."),
                chunk("platform-oracle", "FutureForge AI Knowledge Base", "FutureForge AI Mentor Scope & Capabilities",
                        "FutureForge AI Mentor is FutureForge AI's staff-level technical mentor and career architect. "
                                + "FutureForge AI Mentor coaches users strictly on software engineering, DSA, system design, debugging code, resume strategy, "
                                + "interview prep, career transitions, and FutureForge roadmap milestones."),
                chunk("platform-workflows", "FutureForge AI Knowledge Base", "Core FutureForge Platform Workflows",
                        "1. Profile & Resume Parsing (/profile): Upload PDF resume or update skills, education, semester, and career goal. "
                                + "2. Domain Matching (/domains): Get top 3 calibrated career tracks with prerequisite overlap scores. "
                                + "3. Career Gap Analysis (/analysis): Compare current stack vs target role across programming, frameworks, cloud/CI-CD, and system design. "
                                + "4. Skill Assessment (/roadmap/assessment): 10 MCQs + 2 coding tasks evaluated by the AI virtual compiler before generating roadmaps. "
                                + "5. Roadmap (/roadmap): Track weekly milestones and export full Career Intelligence PDF reports."),
                chunk("track-backend", "Curated Curriculum", "Backend & Distributed Systems Engineering",
                        "Core skills: Java 17, Spring Boot, REST/gRPC APIs, SQL indexing, ACID transactions, MySQL/PostgreSQL, "
                                + "Redis caching, Kafka event streaming, concurrency, unit/integration testing, and OpenTelemetry observability. "
                                + "Official docs: https://spring.io/guides https://docs.oracle.com/en/java/javase/17/docs/api/ https://kafka.apache.org/documentation/"),
                chunk("track-cloud", "Curated Curriculum", "Cloud, DevOps & Platform Engineering",
                        "Core skills: Linux internals, Docker multi-stage builds, Kubernetes pods/deployments/services, "
                                + "Terraform infrastructure as code, GitHub Actions CI/CD, Prometheus/Grafana monitoring, and SRE SLOs. "
                                + "Official docs: https://docs.docker.com/get-started/ https://kubernetes.io/docs/home/ https://developer.hashicorp.com/terraform/docs"),
                chunk("track-ai-rag", "Curated Curriculum", "AI/ML Engineering, LLMs & RAG Systems",
                        "Core skills: Python, PyTorch, scikit-learn, retrieval-augmented generation (RAG), document chunking, "
                                + "BM25 and vector embeddings, prompt grounding, hallucination guardrails, structured JSON outputs, and model evaluation. "
                                + "Official docs: https://pytorch.org/docs/stable/index.html https://scikit-learn.org/stable/user_guide.html https://huggingface.co/docs"),
                chunk("track-fullstack", "Curated Curriculum", "Full-Stack TypeScript & React Web Engineering",
                        "Core skills: TypeScript strict mode, React 19 hooks, React Router, Tailwind CSS, Vitest, React Testing Library, "
                                + "Core Web Vitals, accessibility (WCAG), and secure JWT/OAuth2 refresh token flows. "
                                + "Official docs: https://react.dev/learn https://www.typescriptlang.org/docs/ https://developer.mozilla.org/en-US/"),
                chunk("track-data", "Curated Curriculum", "Data Engineering & Analytics Pipelines",
                        "Core skills: SQL window functions, dimensional modeling, Apache Spark, Apache Airflow orchestration, "
                                + "dbt transformations, streaming ETL/ELT, partitioning, and data quality checks. "
                                + "Official docs: https://spark.apache.org/docs/latest/ https://airflow.apache.org/docs/"),
                chunk("track-security", "Curated Curriculum", "Cybersecurity & Application Security",
                        "Core skills: OWASP Top 10 defenses, XSS/CSRF/SQLi prevention, OAuth2/OIDC, JWT signing & token revocation, "
                                + "password hashing (BCrypt/SHA-256 OTP), rate limiting, and least-privilege container hardening. "
                                + "Official docs: https://owasp.org/www-project-top-ten/ https://cheatsheetseries.owasp.org/"),
                chunk("prep-dsa-sysdesign", "Engineering Interview Guide", "DSA & System Design Interview Preparation",
                        "DSA essentials: Arrays, hash maps, two pointers, sliding window, linked lists, trees, graphs, BFS/DFS, and dynamic programming with Big-O time/space trade-offs. "
                                + "System design essentials: Load balancing, rate limiting, read/write scaling, caching strategies, idempotency keys, message queues, and circuit breakers.")
        );
    }

    private static KnowledgeChunk chunk(String id, String source, String title, String content) {
        Set<String> tokens = tokenize(title + " " + content);
        return new KnowledgeChunk(id, source, title, content, tokens);
    }

    private static Map<String, Double> computeIdf(List<KnowledgeChunk> docs) {
        Map<String, Integer> df = new HashMap<>();
        for (KnowledgeChunk doc : docs) {
            for (String token : doc.tokens()) {
                df.merge(token, 1, Integer::sum);
            }
        }
        Map<String, Double> idf = new HashMap<>();
        int n = docs.size();
        for (Map.Entry<String, Integer> entry : df.entrySet()) {
            idf.put(entry.getKey(), Math.log(1.0 + (double) n / entry.getValue()) + 1.0);
        }
        return idf;
    }

    static Set<String> tokenize(String text) {
        Set<String> tokens = new HashSet<>();
        if (text == null || text.isBlank()) {
            return tokens;
        }
        Matcher m = TOKEN_PATTERN.matcher(text.toLowerCase(Locale.ROOT));
        while (m.find()) {
            String tok = m.group();
            if (!STOPWORDS.contains(tok)) {
                tokens.add(tok);
            }
        }
        return tokens;
    }

    private static String safe(String val) {
        return val == null ? "" : val;
    }
}
