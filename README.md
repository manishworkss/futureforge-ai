<div align="center">

<img src="futureforge-ui/public/logo-brand.png" alt="FutureForge AI" height="76" />

# FutureForge AI

**Enterprise Career Mastery & Talent Verification Platform**

*A full-stack, RBAC-isolated platform combining a strictly gated 9-stage Student Learning Journey, domain-scoped RAG mentorship, server-verified assessments, HMAC-signed QR certification, consent-based HR matching, and local Apple Silicon LoRA fine-tuning.*

[![CI](https://github.com/manishworkss/futureforge-ai/actions/workflows/ci.yml/badge.svg)](https://github.com/manishworkss/futureforge-ai/actions/workflows/ci.yml)
[![Java](https://img.shields.io/badge/Java-17-ED8B00?style=flat-square&logo=openjdk&logoColor=white)](https://adoptium.net)
[![Spring Boot](https://img.shields.io/badge/Spring_Boot-3.3.5-6DB33F?style=flat-square&logo=springboot&logoColor=white)](https://spring.io/projects/spring-boot)
[![React](https://img.shields.io/badge/React-19-61DAFB?style=flat-square&logo=react&logoColor=black)](https://react.dev)
[![TypeScript](https://img.shields.io/badge/TypeScript-6.0-3178C6?style=flat-square&logo=typescript&logoColor=white)](https://www.typescriptlang.org)
[![MySQL](https://img.shields.io/badge/MySQL-8.0-4479A1?style=flat-square&logo=mysql&logoColor=white)](https://www.mysql.com)
[![Flyway](https://img.shields.io/badge/Flyway-V1--V5-CC0200?style=flat-square)](https://flywaydb.org)
[![Docker](https://img.shields.io/badge/Docker-Compose-2496ED?style=flat-square&logo=docker&logoColor=white)](https://www.docker.com)
[![MLX LoRA](https://img.shields.io/badge/LoRA-MLX_Apple_M4-111827?style=flat-square)](ml/finetune/README.md)

[Overview](#overview) · [Learning Journey](#9-stage-student-learning-journey) · [Architecture](#system-architecture) · [API Surface](#api-surface-overview) · [AI & Fine-Tuning](#ai-grounding-rag--local-fine-tuning) · [Quick Start](#quick-start) · [Verification](#verification--quality-gates)

</div>

---

## Overview

**FutureForge AI** replaces static, self-reported learning checklists with verifiable skill progression across both **technical** and **non-technical** career domains.

- **Students** calibrate their profile (or auto-fill from a PDF resume), complete a one-time 30-mark diagnostic baseline, select a recommended or custom career domain, progress through sequentially locked milestones requiring **95%+ mastery**, earn an **HMAC-SHA256 signed certificate** with an offline SVG QR code, and opt in to share verified evidence with employers.
- **Recruiters** operate inside a completely isolated **Recruiter Portal** (`Role.RECRUITER`, separate session tokens and `recruiter_*` tables) where only certified students who explicitly grant `shareWithHr` consent are visible.
- **FutureForge AI Mentor** combines **25 curated RAG knowledge chunks** with IDF-weighted scoring, strict off-topic refusal guardrails, adaptive educational coaching (`v2.3-edu`), live per-student journey context, and `ACTIVE_EXAM_ALERT` anti-cheat protection—compatible with **Groq Cloud** or a **locally fine-tuned Apple M4 MLX / Ollama model**.

### Key Highlights

| Capability | Implementation |
| :--- | :--- |
| **Strict Progressive Locking** | Backend returns HTTP `403` and strips content/URLs for locked milestones |
| **Non-Repeating Mastery Tests** | Unlimited retries with escalating difficulty and Jaccard semantic deduplication |
| **Permanent Audit History** | Initial, milestone, and final exam attempts keep scores, questions, submitted answers, AI feedback, and timestamps |
| **Tamper-Evident Credentials** | Unique `FF-YYYY-XXXXXXXX` code, HMAC-SHA256 signature, iText PDF export, offline SVG QR, public `/verify/:code` endpoint |
| **Zero-Leak Isolation** | JWT-scoped ownership queries, in-memory PDF resume parsing, fresh per-request RAG context, separate Recruiter RBAC |
| **Concurrency Safety** | Row-level `PESSIMISTIC_WRITE` locks in short `TransactionTemplate` blocks; external LLM calls run outside DB transactions |
| **Swappable LLM Backend** | Env-driven `GROQ_API_URL` supports Groq Cloud, Together AI, Ollama, or local `mlx_lm.server` with zero Java edits |

---

## 9-Stage Student Learning Journey

```mermaid
flowchart LR
    S1["01. Profile"] --> S2["02. Initial Assessment"]
    S2 --> S3["03. Domain Selection"]
    S3 --> S4["04. Personalized Roadmap"]
    S4 --> S5["05. Learning Workspace"]
    S5 -->|"95%+ Mastery"| S6["06. Assessments"]
    S6 --> S7["07. Final Certification"]
    S7 --> S8["08. Skill Report"]
    S8 -->|"Opt-In Consent"| S9["09. Career Opportunities"]
```

| Stage | Route | Gate & Policy |
| :--- | :--- | :--- |
| **01 · Profile** | `/profile` | Always unlocked (with **FutureForge AI Mentor**). Requires education, career goal, skills, and interests to unlock downstream stages. Supports in-memory PDF resume parsing (5 MB max, `%PDF-` magic-byte check). |
| **02 · Initial Assessment** | `/journey/initial-assessment` | One-time 30-mark baseline: 5 Beginner (10), 5 Intermediate (10), 5 Advanced (10). Bands: `0–10` Beginner, `11–20` Intermediate, `21–30` Advanced. |
| **03 · Domain Selection** | `/journey/domains` | Generates 4 tailored domain matches plus a **Custom Domain** analyzer (technical & non-technical). Blocks accidental overwrite once progress or certification exists. |
| **04 · Personalized Roadmap** | `/journey/roadmap` | Only Step 1 starts unlocked. Subsequent milestones show title, lock state, and unlock criteria—never locked content or URLs. |
| **05 · Learning Workspace** | `/journey/learn` | Sections A–E (Overview, Core Content, Practice/Projects, validated external URLs, AI Mentor link) + mandatory **95%** mastery test. Completed milestones never downgrade on revision retries. |
| **06 · Assessments** | `/journey/assessments` | Unified server-persisted history across initial, milestone, and final exam attempts (scores, weak areas, AI feedback, questions, submitted answers, timestamps). |
| **07 · Final Certification** | `/journey/final-certification` | Three mandatory tiers (`BEGINNER`, `INTERMEDIATE`, `ADVANCED`; default caps `3 / 3 / 2`, threshold `85%`). Auto-issues PDF + QR certificate on passing all three. |
| **08 · Skill Report** | `/journey/skill-report` | Performance summary and job-readiness analysis backed strictly by persisted database records. |
| **09 · Career Opportunities** | `/journey/opportunities` | Private by default. Explicit `shareWithHr` opt-in unlocks matching with registered HR partners and surfaces live shortlist/interview invitations. |

---

## System Architecture

```mermaid
graph TD
    Student["Student Client: React 19 + Vite :3000"] -->|"REST + Bearer JWT"| API["Spring Boot 3.3.5 API :8080"]
    Recruiter["Recruiter Client: /recruiter"] -->|"Isolated recruiterAccessToken"| API
    Public["Public Verifier: /verify/:code"] -->|"Public Read-Only API"| API
    Student -->|"OAuth2 SSO"| Google["Google OAuth2"]

    API -->|"JPA / HikariCP / Flyway V1-V5"| DB[("MySQL 8.0 / H2 Tests")]
    API -->|"25 JSON Chunks + IDF Scoring"| RAG["KnowledgeRetrievalService"]
    API -->|"OpenAI-Compatible Chat API"| LLM["Groq Cloud or Local MLX / Ollama"]
    API -->|"HTTPS / SMTP"| Mail["Brevo API / Gmail SMTP"]
    API -->|"iText 8.0.5 + PDFBox 3"| PDF["Resume Parse & Certificate PDF"]
```

### Technology Stack

| Layer | Technologies |
| :--- | :--- |
| **Frontend (`futureforge-ui`)** | React 19, TypeScript 6, Vite 8, Tailwind CSS 3.4, Framer Motion, `@base-ui/react`, Axios (single-flight refresh), Lucide Icons, Vitest + React Testing Library |
| **Backend (`futureforge-ai`)** | Java 17, Spring Boot 3.3.5, Spring Security, Spring Data JPA, WebFlux `WebClient`, `jjwt` 0.12.6, Flyway, Lombok, Springdoc OpenAPI |
| **AI & Document Engine** | Groq Cloud (`openai/gpt-oss-120b`), 25-chunk JSON RAG + IDF ranking, 282-example educational SFT JSONL, Apple Silicon MLX LoRA / Unsloth, Apache PDFBox 3.0.1, iText 8.0.5 |
| **Data & Infrastructure** | MySQL 8.0, H2 (`MODE=MySQL` test profile), Docker Compose, multi-stage Dockerfiles, Nginx, GitHub Actions CI |

---

## Security, Data Isolation & Reliability

| Control | Implementation Details |
| :--- | :--- |
| **Authentication & Sessions** | Stateless Bearer JWTs, refresh token rotation, JTI revocation in `revoked_tokens`, `tokenVersion` bump on password reset, Google OAuth2 SSO |
| **Role-Based Access Control** | `/api/recruiter/**` → `ROLE_RECRUITER`; student routes → `ROLE_USER` / `ROLE_ADMIN`; `/api/public/certificates/**` → public read-only (no email or answers) |
| **Horizontal Isolation (IDOR)** | Every lookup scopes to authenticated `user.getId()` or `recruiter.getId()`, returning `403`/`404` across users |
| **Client Storage Hygiene** | `localStorage` holds only auth tokens (`accessToken`, `refreshToken`, `recruiterAccessToken`, `recruiterRefreshToken`); zero learning state depends on browser storage |
| **Exam Integrity** | Answer keys stripped from active exam payloads; `ACTIVE_EXAM_ALERT` injected into mentor system prompt during open initial, milestone, and final exams |
| **HTTP Hardening & Rate Limits** | `RateLimitFilter`, `X-Content-Type-Options: nosniff`, `X-Frame-Options: DENY`, HSTS, `Strict-Origin-When-Cross-Origin` referrer policy, explicit CORS origins |
| **Upload & Input Safety** | PDF magic-byte (`%PDF-`) validation, 5 MB limit, in-memory parsing only, XML delimiter isolation against prompt injection, external URL sanitizer (`JourneySecurityUtils`) |

---

## API Surface Overview

| Group | Base Path | Access | Key Operations |
| :--- | :--- | :--- | :--- |
| **Health & Docs** | `/api/health`, `/swagger-ui.html` | Public (local) | Liveness + DB probe, OpenAPI docs (disabled in `prod`) |
| **Auth** | `/api/auth/**` | Public / Auth | OTP register, login, refresh rotation, logout revocation, forgot/reset password, `/me` |
| **Student Profile** | `/api/profile/**` | `USER`, `ADMIN` | Get/update profile, in-memory PDF resume parse (`POST /upload-resume`) |
| **Learning Journey** | `/api/journey/**` | `USER`, `ADMIN` | Status, initial 30-mark baseline, domain recommend/select, roadmap, locked/unlocked steps, 95% mastery tests, 3-tier final exams, certificate JSON/PDF, skill report, consent, opportunities |
| **Legacy Modules** | `/api/domains/**`, `/api/career/**`, `/api/assessment/**`, `/api/roadmaps/**`, `/api/export/**` | `USER`, `ADMIN` | Retained working domain recommendations, gap analysis, diagnostic tests, roadmaps, PDF export |
| **AI Mentor & Feedback** | `/api/chat/**`, `/api/feedback` | `USER`, `ADMIN` | Multi-session RAG-grounded mentor chat, feedback submission |
| **Recruiter Portal** | `/api/recruiter/**` | `RECRUITER` | Overview, company profile, open jobs CRUD, interviews CRUD, consent-gated `verified-candidates`, shortlist, invite |
| **Public Verification** | `/api/public/certificates/{code}` | Public | Read-only credential authenticity & HMAC-SHA256 verification |

---

## Database Schema (Flyway `V1`–`V5`)

| Migration | Scope |
| :--- | :--- |
| `V1__baseline_schema.sql` | Core `users`, `user_profiles`, `domain_recommendations`, `career_analyses`, `roadmaps`, `roadmap_milestones`, `chat_sessions`, `chat_messages`, `feedback` |
| `V2__enterprise_hardening.sql` | `revoked_tokens`, `otp_verifications`, `token_version`, `auth_audit_logs` |
| `V3__assessment_telemetry_and_catalog.sql` | `assessment_attempts`, `ai_interaction_telemetry` |
| `V4__recruiter_portal_isolation.sql` | Widened `users.role` to `VARCHAR(20)`, isolated `recruiter_profiles`, `recruiter_jobs`, `recruiter_interviews` |
| `V5__student_learning_journey.sql` | 13 domain-independent `journey_*` tables (initial assessments, domain options/selection, roadmaps, steps, step attempts, final exams/attempts, certificates, skill reports, consents, candidate matches, interview invitations) |

Validated automatically by `FlywaySchemaValidationTest` (`ddl-auto: validate` on H2 `MODE=MySQL`).

---

## AI Grounding (RAG) & Local Fine-Tuning

FutureForge AI uses a **two-layer AI design**:

1. **Live Grounding (`KnowledgeRetrievalService` + `CuratedCurriculumCatalog`)**
   - Loads **25 curated chunks** from [futureforge_knowledge_base.json](futureforge-ai/src/main/resources/rag/futureforge_knowledge_base.json) covering all 9 journey stages, policies, **6 technical tracks** (Backend/Distributed, Cloud/K8s, AI/ML/RAG, Full-Stack TS/React, Data Engineering, AppSec), **4 non-technical tracks** (Product Management, UI/UX Design, Digital Marketing/SEO, Business Analysis & Finance), plus **6 educational modules** (CS Fundamentals, DSA Patterns, System Design, Active Recall/Feynman Pedagogy, Debugging/Testing, and Capstone/Final Exam Prep).
   - Ranks via **IDF-weighted lexical scoring + synonym expansion**, injects each student's own artifacts into a fresh per-request list, strips XML tag breakout attempts (`student_journey_context`, `retrieved_knowledge_context`), and blocks off-topic political/sports/celebrity/trivia queries before hitting the LLM.
   - Update knowledge by editing the JSON file and restarting—no Java changes needed.

2. **Weight Fine-Tuning Pipeline ([`ml/finetune/`](ml/finetune/README.md))**
   - **Dataset**: [futureforge_finetune_dataset.jsonl](futureforge-ai/src/main/resources/rag/futureforge_finetune_dataset.jsonl) — `282` validated, deduplicated, secret-free educational SFT examples (`102` seed + `180` across `12` modular `ml/finetune/data/raw/*.jsonl` files), stratified **`224` train / `29` val / `29` test** (`0` near-duplicate pairs `>= 0.80` Jaccard).
   - **Leak-Free Apple M4 MLX Benchmark** (`Qwen2.5-3B-Instruct-4bit`, rank 8, `18` test rows unseen by every adapter):
     - Base (no adapter): loss `4.078` (`ppl 59.035`).
     - **`v1` (`55` iters, safety-first default)**: loss `2.990` (`ppl 19.894`), **`12 / 14`** golden checks (passes politics refusal, direct anti-cheat, consent & pedagogy).
     - `v2-105` (`105` iters, `224` rows): **best educational loss `2.524` (`ppl 12.483`, `-37%` vs `v1`)**, `9 / 14` ungrounded golden checks.
     - `v2.1-balanced` (upsampled stage-2 polish): loss `2.742` (`ppl 15.517`), `11 / 14` golden checks.
   - **Cloud/GPU Alternatives**: [futureforge_lora_free_gpu.ipynb](ml/finetune/notebooks/futureforge_lora_free_gpu.ipynb), [train_lora_unsloth.py](ml/finetune/scripts/train_lora_unsloth.py), [submit_together_job.py](ml/finetune/scripts/submit_together_job.py) (`--dry-run` default), and [Modelfile.futureforge](ml/finetune/configs/Modelfile.futureforge).

```bash
# Start local fine-tuned MLX server on Apple Silicon (v1 safety-first default)
./ml/finetune/scripts/start_local_model.sh

# Switch adapter optionally
ADAPTER_NAME=futureforge-mentor-mlx-edu-v2-best ./ml/finetune/scripts/start_local_model.sh
```

> **Tip (`mlx_lm.server`):** Always pass `GROQ_MODEL=default_model` so `mlx_lm.server` serves your loaded LoRA adapter rather than reloading base weights. Keep Groq (`120B`) for large 15-MCQ / multi-step JSON generation when online.

---

## Application Screenshots

> Captured from local development (`futureforge-ui` + `futureforge-ai`).

| Landing & Portal Entry | Authentication & Google OAuth2 SSO |
| :---: | :---: |
| ![Landing Page](assets/showcase/landing.png) | ![Login & SSO](assets/showcase/auth.png) |

| Career Dashboard & Telemetry | Student Profile & Resume Parser |
| :---: | :---: |
| ![Dashboard](assets/showcase/dashboard.png) | ![Profile](assets/showcase/profile.png) |

| Dynamic Milestone Roadmap | FutureForge AI Mentor |
| :---: | :---: |
| ![Roadmap](assets/showcase/roadmap.png) | ![FutureForge AI Mentor](assets/showcase/chat.png) |

---

## Project Structure

```text
Projectfuture/
├── .github/workflows/ci.yml           # Backend + Frontend CI checks
├── .gitignore                         # Excludes .env, *-local.yml, .venv*, adapters, *.safetensors, *.gguf
├── docker-compose.yml                 # MySQL 8 + Backend + Frontend stack
├── docs/
│   └── ENTERPRISE_ARCHITECTURE_PLAN.md
├── assets/showcase/                   # Application screenshots
├── futureforge-ai/                    # Spring Boot 3.3.5 REST API (Java 17)
│   ├── Dockerfile & .env.example
│   ├── pom.xml
│   └── src/
│       ├── main/java/com/futureforge/ai/
│       │   ├── config/                # SecurityConfig, RateLimitFilter, JwtAuthenticationFilter, JourneyPolicyProperties
│       │   ├── controller/            # 12 REST controllers (incl. StudentJourneyController, RecruiterController)
│       │   ├── dto/ & exception/      # Validated DTOs & GlobalExceptionHandler
│       │   ├── entity/                # Core, Recruiter & 13 Journey entities
│       │   ├── repository/            # 30 JPA repositories (incl. PESSIMISTIC_WRITE queries)
│       │   ├── security/oauth2/       # Google OAuth2 handlers
│       │   ├── service/               # Journey, AI Orchestration, RAG, Catalog, PDF, Auth, OTP
│       │   └── util/                  # JourneySecurityUtils, AiJsonParser, cookies
│       ├── main/resources/
│       │   ├── application*.yml       # Local & prod profiles
│       │   ├── db/migration/          # Flyway V1..V5
│       │   └── rag/                   # 25-chunk JSON corpus + 282-example JSONL dataset
│       └── test/                      # Security, isolation, audit, Flyway & RAG eval tests
├── futureforge-ui/                    # React 19 + TypeScript + Vite SPA (:3000)
│   ├── Dockerfile, nginx.conf, .env.example, vite.config.ts
│   └── src/
│       ├── components/                # layout/, shared/ (QrCodeSvg, JourneyStatusBadge, ProfileLockGate), ui/
│       ├── lib/                       # api.ts, recruiterApi.ts, journeyApi.ts, profileCalibration.ts
│       └── pages/                     # Landing, PortalLanding, Dashboard, Profile, Chat, RecruiterPortal, PublicCertificateVerifyPage, journey/*
└── ml/finetune/                       # Modular ML pipeline
    ├── configs/                       # Ollama Modelfile template
    ├── data/{raw,splits}/             # 12 raw educational files + 224/29/29 stratified splits
    ├── evals/                         # Perplexity benchmarks & 14-check golden results
    ├── notebooks/                     # Colab / Kaggle Unsloth notebook
    └── scripts/                       # Validation, split, eval, MLX server & cloud trainers
```

---

## Quick Start

### Option A: Local Development

**Prerequisites:** JDK 17+, Node.js 20+, MySQL 8.0+, and either a Groq API key or the local MLX server (`./ml/finetune/scripts/start_local_model.sh`).

```bash
# 1. Create local env files (never committed)
cp futureforge-ai/.env.example futureforge-ai/.env
cp futureforge-ui/.env.example futureforge-ui/.env

# 2. Create MySQL database
mysql -u root -p -e "CREATE DATABASE IF NOT EXISTS futureforge_db;"

# 3. Start backend on http://localhost:8080
cd futureforge-ai && ./mvnw spring-boot:run

# 4. Start frontend on http://localhost:3000 (new terminal)
cd futureforge-ui && npm install && npm run dev
```

### Option B: Docker Compose

```bash
docker compose up --build
```

### Environment Variables

| Variable | Default / Required | Purpose |
| :--- | :--- | :--- |
| `SPRING_DATASOURCE_URL` | Local MySQL URL | JDBC connection string |
| `SPRING_DATASOURCE_USERNAME` / `PASSWORD` | Required in `prod` | MySQL credentials |
| `JWT_SECRET` | Required (≥ 256-bit) | JWT signing & certificate HMAC secret |
| `GROQ_API_URL` | `https://api.groq.com/openai/v1/chat/completions` | Any OpenAI-compatible chat completions endpoint |
| `GROQ_MODEL` | `openai/gpt-oss-120b` | Model ID (`default_model` for local `mlx_lm.server`) |
| `GROQ_API_KEY` | Required for cloud LLM | Provider API key (`mlx-local` for local MLX) |
| `GOOGLE_CLIENT_ID` / `GOOGLE_CLIENT_SECRET` | Optional | Google OAuth2 SSO |
| `OAUTH2_REDIRECT_URI` | `http://localhost:3000/oauth2/redirect` | Post-OAuth2 frontend callback |
| `APP_PUBLIC_BASE_URL` | `http://localhost:3000` | Base URL embedded in QR codes & verification links |
| `JOURNEY_STEP_PASS_THRESHOLD` | `95` (`prod` env) | Required mastery % to unlock next roadmap step (`app.journey.*` locally) |
| `JOURNEY_FINAL_PASS_THRESHOLD` | `85` (`prod` env) | Passing % for each final certification exam (`app.journey.*` locally) |
| `JOURNEY_FINAL_*_MAX_ATTEMPTS` | `3` / `3` / `2` (`prod` env) | Attempt caps for Beginner / Intermediate / Advanced |
| `BREVO_API_KEY` / `MAIL_*` | Optional | Transactional OTP & password-reset email delivery |

---

## Verification & Quality Gates

Latest verified results on `main`:

| Suite | Command | Result |
| :--- | :--- | :--- |
| **Backend Offline Tests** | `cd futureforge-ai && ./mvnw test -Dtest='!Live*'` | **70 / 70 passed** (`0` failures, `0` errors) |
| **Frontend Unit Tests** | `cd futureforge-ui && npm run test` | **9 / 9 files · 16 / 16 tests passed** |
| **Frontend Lint** | `cd futureforge-ui && npm run lint` | **0 errors, 0 warnings** |
| **TypeScript Build Check** | `cd futureforge-ui && npx tsc -b` | **Exit `0`** |
| **Production Vite Build** | `cd futureforge-ui && npm run build` | **Built cleanly in `1.05s`** |
| **ML Dataset & Scripts** | `python3 ml/finetune/scripts/validate_and_split.py && python3 -m py_compile ml/finetune/scripts/*.py` | **282 unique examples · 0 dupes · 0 secrets · `224/29/29` split** |

Key backend test suites include `FlywaySchemaValidationTest`, `RecruiterPortalIsolationTest`, `StudentJourneySecurityTest`, `MultiStudentAuditTest`, `KnowledgeRetrievalEvaluationTest`, `Phase1P0SecurityAndOutageTest`, `Phase2HardeningAndConcurrencyTest`, `OtpLockoutSecurityTest`, and `GroqAiServiceResilienceTest`.

---

## Planned Improvements

- Transactional email notifications when recruiters send interview invitations.
- Asynchronous background job queue for long-running AI roadmap/assessment generation.
- Scheduled matching sync when new recruiters register after a student has already consented.
- Optional removal of the unused legacy `RagKnowledgeService.java` duplicate.
- Adding a repository `LICENSE` file if open-sourcing publicly.

---

<div align="center">

Built by **[manishworkss](https://github.com/manishworkss)** · FutureForge AI

</div>
