<div align="center">

<img src="futureforge-ui/public/logo-brand.png" alt="FutureForge AI" height="72" />

### Enterprise AI-Powered Career Development & Mastery Platform

**End-to-end Student Learning Journey, Isolated Recruiter Portal, domain-scoped RAG (`FutureForge AI Mentor`), and OpenAI-compatible LLM integration (Groq Cloud or locally fine-tuned Apple M4 MLX / Ollama weights).**

[![CI](https://github.com/manishworkss/futureforge-ai/actions/workflows/ci.yml/badge.svg)](https://github.com/manishworkss/futureforge-ai/actions/workflows/ci.yml)
[![Spring Boot](https://img.shields.io/badge/Spring_Boot-3.3.5-6DB33F?style=for-the-badge&logo=springboot&logoColor=white)](https://spring.io/projects/spring-boot)
[![React](https://img.shields.io/badge/React-19-61DAFB?style=for-the-badge&logo=react&logoColor=black)](https://react.dev)
[![TypeScript](https://img.shields.io/badge/TypeScript-6.0-3178C6?style=for-the-badge&logo=typescript&logoColor=white)](https://www.typescriptlang.org)
[![MySQL](https://img.shields.io/badge/MySQL-8.0-4479A1?style=for-the-badge&logo=mysql&logoColor=white)](https://www.mysql.com)
[![Flyway](https://img.shields.io/badge/Flyway-V1--V5-CC0200?style=for-the-badge)](https://flywaydb.org)
[![Docker](https://img.shields.io/badge/Docker-Multi--Stage-2496ED?style=for-the-badge&logo=docker&logoColor=white)](https://www.docker.com)

</div>

---

## Overview

**FutureForge AI** replaces static generic course lists with a strictly gated, server-verified **9-Stage Student Learning Journey** supporting both **technical** and **non-technical** career domains:

1. **01 · Profile** — Academic background, career goal, skills, interests, links, or in-memory PDF resume extraction (only `01 · Profile` and **FutureForge AI Mentor** are unlocked until calibrated).
2. **02 · Initial Assessment** — One-time 30-mark baseline (`5 Beginner × 2`, `5 Intermediate × 2`, `5 Advanced × 2`; bands `0–10` Beginner, `11–20` Intermediate, `21–30` Advanced) with permanent AI diagnostic analysis.
3. **03 · Domain Selection** — 4 personalized AI recommendations plus a **Custom Domain** analyzer (technical & non-technical tracks).
4. **04 · Personalized Roadmap** — Dynamic sequential milestones (`Step 1` unlocked; `Step 2+` and Final Certification locked server-side; existing progress cannot be accidentally overwritten).
5. **05 · Learning Workspace** — Structured sections: Learning Overview, In-Depth Content, Practice & Mini-Projects, server-validated external resources, AI Mentor context link, and mandatory step-wise **95% mastery test** with unlimited unique retries (Jaccard semantic deduplication + escalating difficulty).
6. **06 · Assessments** — Persistent audit history storing scores, weak areas, AI feedback, questions, submitted answers, and timestamps across sessions.
7. **07 · Final Certification** — Three mandatory exams (`Beginner`, `Intermediate`, `Advanced`; configurable attempt caps `3 / 3 / 2`) issuing an HMAC-SHA256 signed certificate (`FF-YYYY-XXXXXXXX`), downloadable iText PDF, offline SVG QR code, public `/verify/:certificateCode` registry check, and Add to LinkedIn export.
8. **08 · Skill Report** — Competency & readiness report strictly backed by real database assessment records.
9. **09 · Career Opportunities** — Consent-gated HR matching (private by default until explicit `shareWithHr` opt-in), shortlisting, and interview invitations connected to the isolated **Recruiter Portal**.

---

## Application Screenshots

> Earlier captures from local development (`futureforge-ui` + `futureforge-ai`).

| Landing & Interactive Command Center | Authentication & Google OAuth2 SSO |
| :---: | :---: |
| ![Landing Page](assets/showcase/landing.png) | ![Login & SSO](assets/showcase/auth.png) |
| **Responsive Landing Hero & Portal Entry** | **JWT Credentials & Google OAuth2 Single Sign-On** |

| Career Dashboard & AI Telemetry | Student Profile & PDF Resume Parser |
| :---: | :---: |
| ![Dashboard](assets/showcase/dashboard.png) | ![Profile](assets/showcase/profile.png) |
| **Profile Progress, Journey Status & Mentor Feed** | **Boxed Profile Editor & Resume Auto-Fill** |

| Dynamic Milestone Roadmap | FutureForge AI Mentor |
| :---: | :---: |
| ![Roadmap](assets/showcase/roadmap.png) | ![FutureForge AI Mentor](assets/showcase/chat.png) |
| **Sequential Mastery Curriculum & Tracking** | **Context-Aware, RAG-Grounded Guidance** |

---

## System Architecture

```mermaid
graph TD
    Student["Student Browser (React 19 + Vite :3000)"] -->|"REST + Bearer JWT"| API["Spring Boot 3.3.5 API (:8080)"]
    Recruiter["Recruiter Browser (/recruiter)"] -->|"Isolated recruiterAccessToken"| API
    Public["Public Verifier (/verify/:code)"] -->|"GET /api/public/certificates/:code"| API
    Student -->|"OAuth2 Redirect"| Google["Google OAuth2 Provider"]

    API -->|"Spring Data JPA / HikariCP / Flyway V1-V5"| DB[("MySQL 8.0 / H2 Test DB")]
    API -->|"RAG Corpus: 19 JSON Chunks + IDF Scoring"| RAG["KnowledgeRetrievalService"]
    API -->|"OpenAI-Compatible Chat Completions"| LLM["Groq Cloud or Local MLX / Ollama"]
    API -->|"HTTPS Port 443 / SMTP Port 587"| Mail["Brevo HTTP API / Gmail SMTP"]
    API -->|"iText 8.0.5 + PDFBox 3"| PDF["In-Memory Resume Parse & Certificate/Report PDF"]
```

### Tech Stack

| Layer | Technologies | Responsibilities |
| :--- | :--- | :--- |
| **Frontend (`futureforge-ui`)** | React 19, TypeScript 6, Vite 8, Tailwind CSS 3.4, Framer Motion, `@base-ui/react`, Axios, Lucide, Vitest | Landing, Student & Recruiter portals, 9-stage Learning Journey UI, offline SVG QR generator, public certificate verification |
| **Backend (`futureforge-ai`)** | Java 17, Spring Boot 3.3.5, Spring Security, Spring Data JPA, WebFlux `WebClient`, `jjwt` 0.12.6, Flyway | RBAC & portal isolation, JWT rotation/revocation, pessimistic row locks, RAG guardrails, journey orchestration, PDF rendering |
| **AI & Fine-Tuning (`ml/finetune`)** | Groq Cloud (`openai/gpt-oss-120b`), 19-chunk JSON RAG + IDF ranking, 102-example SFT JSONL, Apple Silicon MLX LoRA / Colab Unsloth | Domain-scoped mentorship, anti-cheat `ACTIVE_EXAM_ALERT`, structured JSON assessments/roadmaps, local LoRA weight training |
| **Database & Containers** | MySQL 8.0, H2 (`MODE=MySQL` tests), Flyway `V1`–`V5`, Multi-stage Dockerfiles | 30 JPA repositories across student, recruiter, telemetry, and domain-independent `journey_*` tables |

---

## Security, Data Isolation & Persistence

- **Strict Cross-Portal RBAC**: `/api/recruiter/**` requires `Role.RECRUITER` with separate `recruiterAccessToken` / `recruiterRefreshToken` browser storage and dedicated `recruiter_*` tables. Student APIs (`/api/profile/**`, `/api/domains/**`, `/api/career/**`, `/api/assessment/**`, `/api/roadmaps/**`, `/api/chat/**`, `/api/export/**`, `/api/journey/**`) require `USER` or `ADMIN`.
- **Per-Student Ownership Isolation**: All reads/writes/deletes bind strictly to the authenticated JWT principal (`findByIdAndRoadmapUserId`, ownership checks returning `403`/`404`, single-use JTI assessment tokens). In-memory PDF resume parsing never writes raw PDFs to shared disk, and RAG retrieval builds a fresh local list per request.
- **Sequential Progression & Anti-Cheat**: Locked roadmap steps return HTTP `403` and omit content/resource links in overview responses. `ACTIVE_EXAM_ALERT` is injected into the AI Mentor system context during open initial, milestone, and final certification exams.
- **Permanent History & Concurrency Safety**: Zero learning state depends on `localStorage`/`sessionStorage`. Row-level `PESSIMISTIC_WRITE` locks inside short `TransactionTemplate` blocks prevent concurrent double-submissions while keeping external LLM calls outside database transactions. Completed milestones never downgrade on failed revision retries, and original `completedAt` timestamps are preserved.
- **Consent-Gated HR Visibility**: Certified candidates stay private by default; recruiters see only candidates with active `shareWithHr == true` consent (re-checked on list, shortlist, and invite). Public verification exposes credential metadata/signature only—never email or exam answers.
- **Hardened HTTP & Auth**: Rate limiting (`RateLimitFilter`), security headers (`nosniff`, `DENY` frames, HSTS, strict referrer policy), refresh token rotation + JTI revocation, `tokenVersion` invalidation on password reset, and secret-free `.env` config.

---

## Project Structure

```text
Projectfuture/
├── .gitignore                         # Excludes .env, *-local.yml, .venv*, adapters, *.safetensors, *.gguf
├── README.md
├── docker-compose.yml
├── assets/showcase/                   # Application screenshots
├── futureforge-ai/                    # Spring Boot 3.3.5 REST API (Java 17)
│   ├── .env.example
│   ├── Dockerfile
│   ├── pom.xml
│   └── src/
│       ├── main/java/com/futureforge/ai/
│       │   ├── config/                # SecurityConfig, RateLimitFilter, JwtAuthenticationFilter, JourneyPolicyProperties
│       │   ├── controller/            # Auth, Profile, Domains, Career, Assessment, Roadmap, Chat, Export, Feedback, Health, Recruiter, StudentJourney
│       │   ├── entity/                # Core + Recruiter + 13 Journey JPA entities
│       │   ├── repository/            # 30 Spring Data JPA repositories (incl. PESSIMISTIC_WRITE lock queries)
│       │   ├── service/               # AiOrchestrationService, KnowledgeRetrievalService, CuratedCurriculumCatalog, StudentJourneyService, JourneyAiService, PDF/Auth/OTP
│       │   └── util/                  # JourneySecurityUtils (Jaccard dedup, URL sanitizer, HMAC-SHA256)
│       ├── main/resources/
│       │   ├── application.yml        # Local defaults importing optional .env
│       │   ├── application-prod.yml   # Flyway validate + env-driven production config
│       │   ├── db/migration/          # V1..V5 Flyway migrations
│       │   └── rag/
│       │       ├── futureforge_knowledge_base.json     # 19 curated RAG chunks (policies + tech + non-tech)
│       │       └── futureforge_finetune_dataset.jsonl  # 102 validated SFT chat examples
│       └── test/                      # Security, Flyway, Multi-Student Audit, Journey & RAG Eval tests
├── futureforge-ui/                    # React 19 + TypeScript + Vite SPA (:3000)
│   ├── .env.example
│   ├── Dockerfile & nginx.conf
│   ├── vite.config.ts
│   └── src/
│       ├── components/                # layout (Sidebar, AppLayout, Navbar), shared (JourneyStatusBadge, QrCodeSvg, ProfileLockGate), ui
│       ├── lib/                       # api.ts, recruiterApi.ts, journeyApi.ts, profileCalibration.ts
│       └── pages/                     # Landing, PortalLanding, Dashboard, Profile, Chat, RecruiterPortal, PublicCertificateVerifyPage, journey/*
└── ml/finetune/                       # Local Apple M4 MLX LoRA & Cloud fine-tuning workflow
    ├── README.md
    ├── validate_and_split.py          # Validator + deterministic 87/15 train/val split
    ├── train_lora_unsloth.py          # Unsloth LoRA script (Colab/Kaggle/Linux CUDA)
    ├── submit_together_job.py         # Managed Together AI LoRA CLI (--dry-run default)
    ├── eval_model.py                  # OpenAI-compatible 5-check golden evaluator
    ├── futureforge_lora_free_gpu.ipynb # Ready-to-run Colab/Kaggle notebook (Transformers 5.x compatible)
    ├── Modelfile.futureforge          # Ollama Modelfile template
    └── data/                          # train.jsonl (87), val.jsonl (15), valid.jsonl (15)
```

---

## Local Development Setup

### Prerequisites
- **Java JDK 17+** (`./mvnw` wrapper included)
- **Node.js 20+** and **npm**
- **MySQL 8.0+** running locally on port `3306`
- **LLM Endpoint**: Groq API key (default) **or** a local OpenAI-compatible MLX / Ollama server

### 1. Configure Environment Variables (Never Commit `.env`)

```bash
cp futureforge-ai/.env.example futureforge-ai/.env
cp futureforge-ui/.env.example futureforge-ui/.env
```

Key backend variables in `futureforge-ai/.env`:
- **Database**: `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD`
- **Auth**: `JWT_SECRET`, optional `GOOGLE_CLIENT_ID`, `GOOGLE_CLIENT_SECRET`, `OAUTH2_REDIRECT_URI`
- **LLM Endpoint (swappable with zero code changes)**:
  - `GROQ_API_URL` (default: `https://api.groq.com/openai/v1/chat/completions`)
  - `GROQ_MODEL` (default: `openai/gpt-oss-120b`)
  - `GROQ_API_KEY`
- **Journey Policies (optional)**: `APP_PUBLIC_BASE_URL` (default `http://localhost:3000`), `JOURNEY_INITIAL_BEGINNER_MAX` (`10`), `JOURNEY_INITIAL_INTERMEDIATE_MAX` (`20`), `JOURNEY_STEP_PASS_THRESHOLD` (`95`), `JOURNEY_FINAL_PASS_THRESHOLD` (`85`), `JOURNEY_FINAL_*_MAX_ATTEMPTS` (`3/3/2`).

### 2. Initialize MySQL & Run Backend (`http://localhost:8080`)

```sql
CREATE DATABASE IF NOT EXISTS futureforge_db;
```

```bash
cd futureforge-ai
./mvnw spring-boot:run
```

Swagger UI: `http://localhost:8080/swagger-ui.html` · Health probe: `http://localhost:8080/api/health`

### 3. Run Frontend (`http://localhost:3000`)

```bash
cd futureforge-ui
npm install
npm run dev
```

---

## AI Grounding (RAG) & Local Fine-Tuning

- **Live RAG Grounding**: Edit [futureforge_knowledge_base.json](futureforge-ai/src/main/resources/rag/futureforge_knowledge_base.json) (`19` chunks covering all 9 journey stages, policies, 6 technical tracks, and 4 non-technical tracks) and restart the backend—no Java changes required.
- **Weight Fine-Tuning Pipeline**: See [ml/finetune/README.md](ml/finetune/README.md) for dataset validation (`102` unique examples), deterministic splitting (`87` train / `15` val), **Apple Silicon MLX LoRA** training, **Google Colab / Unsloth** (`futureforge_lora_free_gpu.ipynb`), **Together AI** submission, and `eval_model.py` golden evaluation.

---

## Verification

- **Backend Offline Test Suite** (includes `FlywaySchemaValidationTest`, `RecruiterPortalIsolationTest`, `StudentJourneySecurityTest`, `MultiStudentAuditTest`, `KnowledgeRetrievalEvaluationTest`):
  ```bash
  cd futureforge-ai && ./mvnw test -Dtest='!Live*'
  ```
- **Frontend Type-Check, Production Build & Unit Tests**:
  ```bash
  cd futureforge-ui && npx tsc --noEmit && npm run build && npm test
  ```
- **Fine-Tuning Dataset Validation**:
  ```bash
  python3 ml/finetune/validate_and_split.py && python3 -m py_compile ml/finetune/*.py
  ```
