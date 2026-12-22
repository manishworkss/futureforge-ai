package com.futureforge.ai.service;

import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Curated taxonomy and verified official documentation catalog used to ground
 * AI recommendations, career gap analyses, and curriculum roadmaps.
 */
@Component
public class CuratedCurriculumCatalog {

    private record TrackCatalog(String trackName, List<String> keywords, List<String> verifiedUrls, String coreCompetencies) {}

    private static final List<TrackCatalog> CATALOG = List.of(
            new TrackCatalog(
                    "Backend & Distributed Systems Engineering",
                    List.of("java", "spring", "backend", "microservice", "distributed", "api", "sql", "kafka", "staff"),
                    List.of(
                            "https://spring.io/guides",
                            "https://docs.oracle.com/en/java/",
                            "https://www.postgresql.org/docs/current/",
                            "https://kafka.apache.org/documentation/",
                            "https://redis.io/docs/",
                            "https://roadmap.sh/backend"
                    ),
                    "Concurrency control, ACID transactions, REST/gRPC contracts, event streaming (Kafka), distributed caching (Redis), observability (OpenTelemetry)"
            ),
            new TrackCatalog(
                    "Cloud & Platform Engineering",
                    List.of("cloud", "devops", "sre", "platform", "kubernetes", "docker", "terraform", "aws", "ci/cd"),
                    List.of(
                            "https://docs.docker.com/get-started/",
                            "https://kubernetes.io/docs/home/",
                            "https://developer.hashicorp.com/terraform/docs",
                            "https://prometheus.io/docs/introduction/overview/",
                            "https://roadmap.sh/devops"
                    ),
                    "Multi-stage containerization, Kubernetes scheduling & networking, Infrastructure-as-Code (Terraform), GitHub Actions CI/CD, SLIs/SLOs"
            ),
            new TrackCatalog(
                    "Machine Learning & AI Systems",
                    List.of("ai", "ml", "machine learning", "deep learning", "llm", "data science", "pytorch", "mlops", "python"),
                    List.of(
                            "https://pytorch.org/docs/stable/index.html",
                            "https://scikit-learn.org/stable/user_guide.html",
                            "https://huggingface.co/docs",
                            "https://fastapi.tiangolo.com/",
                            "https://roadmap.sh/ai-data-scientist"
                    ),
                    "Feature engineering, PyTorch model training & evaluation, RAG/embedding retrieval, FastAPI model serving, drift monitoring & evaluation harnesses"
            ),
            new TrackCatalog(
                    "Full-Stack Web Engineering",
                    List.of("react", "typescript", "javascript", "frontend", "full stack", "fullstack", "node", "web", "next"),
                    List.of(
                            "https://react.dev/learn",
                            "https://www.typescriptlang.org/docs/",
                            "https://developer.mozilla.org/en-US/docs/Web",
                            "https://nodejs.org/docs/latest/api/",
                            "https://roadmap.sh/full-stack"
                    ),
                    "Strict TypeScript state modeling, accessible responsive UI (WCAG AA), API error handling & auth refresh, automated Testing Library suites"
            ),
            new TrackCatalog(
                    "Data Engineering & Analytics",
                    List.of("data engineer", "analytics", "spark", "dbt", "airflow", "etl", "elt", "warehouse", "pipeline"),
                    List.of(
                            "https://spark.apache.org/docs/latest/",
                            "https://docs.getdbt.com/docs/introduction",
                            "https://airflow.apache.org/docs/",
                            "https://www.postgresql.org/docs/current/",
                            "https://roadmap.sh/data-engineer"
                    ),
                    "Columnar storage, idempotent ELT transformations (dbt), DAG orchestration (Airflow), streaming ingestion, data quality contracts"
            ),
            new TrackCatalog(
                    "Cybersecurity & Application Security",
                    List.of("security", "cyber", "appsec", "owasp", "devsecops", "soc", "pentest", "iam"),
                    List.of(
                            "https://owasp.org/www-project-top-ten/",
                            "https://cheatsheetseries.owasp.org/",
                            "https://portswigger.net/web-security",
                            "https://roadmap.sh/cyber-security"
                    ),
                    "Threat modeling, OWASP Top 10 mitigations, OAuth2/JWT hardening, secret lifecycle governance, static/dynamic security testing"
            ),
            new TrackCatalog(
                    "Product Management & Strategy",
                    List.of("product", "pm", "roadmap", "stakeholder", "agile", "scrum", "prd", "strategy"),
                    List.of(
                            "https://roadmap.sh/product-manager",
                            "https://www.svpg.com/articles/",
                            "https://www.atlassian.com/agile/product-management"
                    ),
                    "User discovery, PRD writing, RICE prioritization, activation/retention metrics, A/B testing, go-to-market execution"
            ),
            new TrackCatalog(
                    "UI/UX Design & Design Systems",
                    List.of("ux", "ui", "design", "figma", "wireframe", "prototype", "accessibility", "usability"),
                    List.of(
                            "https://www.nngroup.com/articles/",
                            "https://help.figma.com/",
                            "https://www.w3.org/WAI/standards-guidelines/wcag/",
                            "https://roadmap.sh/ux-design"
                    ),
                    "User research, information architecture, Figma design tokens, prototyping, usability testing, WCAG AA accessibility"
            ),
            new TrackCatalog(
                    "Digital Marketing & Growth Analytics",
                    List.of("marketing", "seo", "growth", "content", "campaign", "ads", "cro", "social media"),
                    List.of(
                            "https://developers.google.com/search/docs",
                            "https://skillshop.withgoogle.com/",
                            "https://analytics.google.com/"
                    ),
                    "Technical/content SEO, funnel conversion optimization, CAC/LTV unit economics, lifecycle email, GA4 attribution"
            ),
            new TrackCatalog(
                    "Business Analysis & Finance",
                    List.of("finance", "financial", "accounting", "fp&a", "business analyst", "excel", "consulting", "valuation"),
                    List.of(
                            "https://www.cfainstitute.org/",
                            "https://corporatefinanceinstitute.com/resources/",
                            "https://www.postgresql.org/docs/current/"
                    ),
                    "Requirements elicitation, P&L/cash-flow modeling, variance analysis, unit economics, SQL reporting, executive communication"
            )
    );

    public String getTaxonomySummary() {
        StringBuilder sb = new StringBuilder("Approved Industry Career Tracks & Core Competencies:\n");
        for (TrackCatalog track : CATALOG) {
            sb.append("- ").append(track.trackName())
              .append(": ").append(track.coreCompetencies()).append("\n");
        }
        return sb.toString();
    }

    public String getGroundingPromptForRole(String targetRoleOrDomain) {
        String query = targetRoleOrDomain == null ? "" : targetRoleOrDomain.toLowerCase(Locale.ROOT);
        Map<String, TrackCatalog> matched = new LinkedHashMap<>();

        for (TrackCatalog track : CATALOG) {
            for (String kw : track.keywords()) {
                if (query.contains(kw)) {
                    matched.put(track.trackName(), track);
                    break;
                }
            }
        }

        if (matched.isEmpty()) {
            matched.put(CATALOG.get(0).trackName(), CATALOG.get(0));
            matched.put(CATALOG.get(1).trackName(), CATALOG.get(1));
        }

        StringBuilder sb = new StringBuilder();
        sb.append("Verified Official Resource Catalog (prefer these authoritative URLs instead of inventing unverified links):\n");
        for (TrackCatalog track : matched.values()) {
            sb.append("Track: ").append(track.trackName()).append("\n");
            sb.append("Competencies: ").append(track.coreCompetencies()).append("\n");
            sb.append("Verified Official URLs: ").append(String.join(", ", track.verifiedUrls())).append("\n");
        }
        return sb.toString();
    }
}
