# FutureForge AI — Backend

Spring Boot 3.3.5 REST API powering FutureForge AI's authentication, in-memory PDF resume parsing, 9-stage Student Learning Journey, consent-gated Recruiter Portal, 25-chunk RAG FutureForge AI Mentor, HMAC-SHA256 QR certificates, and async email delivery.

## Tech Stack

- **Java 17** + **Spring Boot 3.3.5**
- **MySQL 8.0** (local/prod) & **H2** (`MODE=MySQL` test profile)
- **Flyway (`V1`–`V5`)** schema migrations (`ddl-auto: validate` in prod/test)
- **Spring Security** + JWT (`jjwt 0.12.6`, refresh rotation, JTI revocation) + **Google OAuth2**
- **OpenAI-Compatible LLM** (`GROQ_API_URL`, defaults to Groq `openai/gpt-oss-120b`; also supports local MLX / Ollama / Together AI)
- **Apache PDFBox 3.0.1** & **iText 8.0.5** for resume extraction and certificate/report PDFs
- **Springdoc OpenAPI (`2.6.0`)** for Swagger UI (disabled in `prod`)

## Quick Start

```bash
cd futureforge-ai
cp .env.example .env   # never commit .env
mysql -u root -p -e "CREATE DATABASE IF NOT EXISTS futureforge_db;"
./mvnw spring-boot:run
```

Runs on `http://localhost:8080` (`GET /api/health`).

## Tests

```bash
# Offline test suite (70+ unit, security, isolation, Flyway & RAG evaluation tests)
./mvnw test -Dtest='!Live*' -B
```

## Key API Groups

| Base Path | Access | Scope |
| :--- | :--- | :--- |
| `/health`, `/api/health` | Public | Liveness & DB readiness check |
| `/api/auth/**` | Public / Auth | OTP register, login, refresh rotation, logout revocation, forgot/reset password, `/me` |
| `/api/profile/**` | `USER`, `ADMIN` | Profile CRUD & in-memory PDF resume extraction |
| `/api/journey/**` | `USER`, `ADMIN` | 9-stage Learning Journey (initial 30-mark test, domains, locked roadmap, 95% mastery tests, 3-tier finals, certs, skill report, consent, opportunities) |
| `/api/domains/**`, `/api/career/**`, `/api/assessment/**`, `/api/roadmaps/**`, `/api/export/**` | `USER`, `ADMIN` | Core career recommendations, gap analysis, diagnostic tests, roadmaps, PDF export |
| `/api/chat/**`, `/api/feedback` | `USER`, `ADMIN` | Multi-session RAG-grounded **FutureForge AI Mentor** (`v2.3-edu`) & feedback |
| `/api/recruiter/**` | `RECRUITER` | Isolated company profile (triggers match sync across consented students), jobs CRUD, interviews CRUD, consent-gated `verified-candidates`, shortlist, email-backed invites |
| `/api/public/certificates/{code}` | Public | Read-only HMAC-SHA256 certificate verification |

## Project Structure

```text
src/main/
├── java/com/futureforge/ai/
│   ├── config/          # SecurityConfig, RateLimitFilter, JwtAuthenticationFilter, JourneyPolicyProperties
│   ├── controller/      # 12 REST controllers
│   ├── dto/ & exception/# Validated DTOs & GlobalExceptionHandler
│   ├── entity/          # Core, Recruiter & 13 Journey entities
│   ├── repository/      # 30 Spring Data JPA repositories
│   ├── security/oauth2/ # Google OAuth2 handlers
│   ├── service/         # Journey, AI Orchestration, 25-chunk RAG, PDF, Async Email, Auth, OTP
│   └── util/            # JourneySecurityUtils, AiJsonParser, cookies
└── resources/
    ├── db/migration/    # Flyway V1..V5
    └── rag/             # futureforge_knowledge_base.json (25 chunks) + futureforge_finetune_dataset.jsonl (282 examples)
```
