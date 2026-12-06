<div align="center">

<img src="futureforge-ui/public/logo-brand.png" alt="FutureForge AI" height="72" />

### Enterprise AI-Powered Career Development Platform

**Autonomous SaaS platform combining Groq Cloud LLM reasoning (`openai/gpt-oss-120b`), diagnostic skill assessments, milestone roadmaps, and real-time Staff-level mentorship.**

[![CI](https://github.com/manishworkss/futureforge-ai/actions/workflows/ci.yml/badge.svg)](https://github.com/manishworkss/futureforge-ai/actions/workflows/ci.yml)
[![AI Engine](https://img.shields.io/badge/AI_Engine-Groq_openai%2Fgpt--oss--120b-06B6D4?style=for-the-badge)](https://groq.com)
[![Spring Boot](https://img.shields.io/badge/Spring_Boot-3.3.5-6DB33F?style=for-the-badge&logo=springboot&logoColor=white)](https://spring.io/projects/spring-boot)
[![React](https://img.shields.io/badge/React-19-61DAFB?style=for-the-badge&logo=react&logoColor=black)](https://react.dev)
[![TypeScript](https://img.shields.io/badge/TypeScript-6.0-3178C6?style=for-the-badge&logo=typescript&logoColor=white)](https://www.typescriptlang.org)
[![MySQL](https://img.shields.io/badge/MySQL-8.0-4479A1?style=for-the-badge&logo=mysql&logoColor=white)](https://www.mysql.com)
[![Docker](https://img.shields.io/badge/Docker-Multi--Stage-2496ED?style=for-the-badge&logo=docker&logoColor=white)](https://www.docker.com)

</div>

---

## Overview

**FutureForge AI** bridges the gap between existing developer skills and target engineering roles. Instead of static generic learning lists, the platform parses a candidate's PDF resume and technical profile, diagnoses skill gaps through server-verified MCQ and code evaluation challenges, recommends high-fit tech domains, generates multi-week milestone roadmaps, exports formatted PDF career dossiers, and provides an interactive **Oracle AI Mentor**.

---

## Application Screenshots

> Captured directly from the running local application (`futureforge-ui` + `futureforge-ai` + Groq Cloud).

| Landing & Interactive Command Center | Authentication & Google OAuth2 SSO |
| :---: | :---: |
| ![Landing Page](assets/showcase/landing.png) | ![Login & SSO](assets/showcase/auth.png) |
| **Responsive Landing Hero & Live Product Preview** | **JWT Credentials & Google OAuth2 Single Sign-On** |

| Career Dashboard & AI Telemetry | Neural Profile & PDF Resume Parser |
| :---: | :---: |
| ![Dashboard](assets/showcase/dashboard.png) | ![Profile](assets/showcase/profile.png) |
| **Profile Progress, Current Milestone & Mentor Feed** | **Skills Matrix & Automated PDF Resume Extraction** |

| Dynamic Milestone Roadmap | Conversational AI Mentor (Oracle) |
| :---: | :---: |
| ![Roadmap](assets/showcase/roadmap.png) | ![Oracle AI Chat](assets/showcase/chat.png) |
| **8-Week Phase Curriculum & Progress Tracking** | **Context-Aware Guidance with Live Code Examples** |

---

## System Architecture

```mermaid
graph TD
    Client["Client Browser (React 19 + Vite + Tailwind CSS)"] -->|REST + Bearer JWT| API["Spring Boot 3.3.5 API (:8080)"]
    Client -->|OAuth2 Redirect| Google["Google OAuth2 Provider"]

    API -->|Spring Data JPA / HikariCP| DB[("MySQL 8.0 / H2 Test DB")]
    API -->|WebClient REST + JSON Mode| Groq["Groq Cloud API (openai/gpt-oss-120b)"]
    API -->|HTTPS Port 443 / SMTP Port 587| Mail["Brevo HTTP API / Gmail SMTP"]
    API -->|iText Core + PDFBox| PDF["PDF Resume Parsing & Career Report Export"]
```

### Tech Stack

| Layer | Technologies | Responsibilities |
| :--- | :--- | :--- |
| **Frontend (`futureforge-ui`)** | React 19, TypeScript 6, Vite 8, Tailwind CSS 3.4, Framer Motion, `@base-ui/react`, Axios, Lucide | Landing showcase, auth flows, diagnostic assessments, interactive roadmap UI, Markdown mentor chat |
| **Backend (`futureforge-ai`)** | Java 17, Spring Boot 3.3.5, Spring Security, Spring Data JPA, WebFlux `WebClient`, `jjwt` 0.12.6 | Stateless JWT auth, Google OAuth2, OTP verification, AI orchestration, server-side assessment grading |
| **AI & Documents** | Groq Cloud (`openai/gpt-oss-120b`), Apache PDFBox 3, iText 8.0.5 | Resume text extraction, domain matching, gap analysis, roadmap generation, downloadable PDF dossiers |
| **Database & DevOps** | MySQL 8, H2 (tests), Multi-stage Docker, Vercel (`vercel.json`) | Persistent user/roadmap/chat schemas, containerized builds, SPA deployment |

---

## Project Structure

```text
futureforge-ai/
├── .gitignore
├── README.md
├── assets/
│   └── showcase/                      # Real application screenshots
├── futureforge-ai/                    # Spring Boot 3.3.5 REST API (Java 17)
│   ├── .dockerignore
│   ├── .env.example                   # Backend secret template (copy to .env)
│   ├── Dockerfile
│   ├── DEPLOYMENT.md
│   ├── pom.xml
│   └── src/
│       ├── main/java/com/futureforge/ai/
│       │   ├── config/                # Security, CORS, JWT filter, Groq WebClient
│       │   ├── controller/            # REST endpoints (Auth, Profile, Domains, Career, Assessment, Roadmap, Chat, Export, Feedback, Health)
│       │   ├── dto/
│       │   │   ├── request/           # Validated request payloads
│       │   │   └── response/          # Typed API responses & AI schemas
│       │   ├── entity/                # JPA entities + enums
│       │   ├── exception/             # Global exception handling
│       │   ├── repository/            # Spring Data JPA repositories
│       │   ├── security/oauth2/       # Google OAuth2 user service & handlers
│       │   ├── service/               # Business logic, AI orchestration, PDF, Email, JWT
│       │   └── util/                  # HTTP cookie helpers
│       ├── main/resources/
│       │   ├── application.yml        # Base config importing optional .env & local profile
│       │   ├── application-prod.yml   # Production profile (100% env-driven)
│       │   ├── application-local.yml.example
│       │   └── schema.sql
│       └── test/                      # Unit, security scoring & Groq integration tests
└── futureforge-ui/                    # React 19 + TypeScript + Vite SPA
    ├── .env.example                   # Frontend env template (copy to .env)
    ├── .gitignore
    ├── vercel.json
    ├── vite.config.ts                 # Dev server on port 3000
    └── src/
        ├── components/
        │   ├── layout/                # Navbar, Sidebar, Footer, AppLayout
        │   ├── shared/                # Feedback module
        │   └── ui/                    # Reusable Base-UI & shadcn-style primitives
        ├── lib/                       # Axios client & utilities
        └── pages/                     # Landing, Dashboard, Auth, Profile, Domains, Analysis, Roadmap, Assessment, Chat
```

---

## Local Development Setup

### Prerequisites
- **Java JDK 17+** (Maven wrapper `./mvnw` included)
- **Node.js 20+** and **npm**
- **MySQL 8.0+** running locally on port `3306`
- **Groq API Key** from [console.groq.com](https://console.groq.com)

### 1. Configure Environment Variables (Secrets Kept Out of Git)

Create your local `.env` files from the provided templates (`.env` and `application-local.yml` are strictly `.gitignore`d):

```bash
# Backend environment
cp futureforge-ai/.env.example futureforge-ai/.env

# Frontend environment
cp futureforge-ui/.env.example futureforge-ui/.env
```

Edit `futureforge-ai/.env` and set your local values (`SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD`, `JWT_SECRET`, `GROQ_API_KEY`, optional Google OAuth2 and SMTP/Brevo keys).

### 2. Initialize MySQL Database

```sql
CREATE DATABASE IF NOT EXISTS futureforge_db;
```

### 3. Start Backend (`http://localhost:8080`)

```bash
cd futureforge-ai
./mvnw spring-boot:run
```

Swagger UI is available at `http://localhost:8080/swagger-ui.html`.

### 4. Start Frontend (`http://localhost:3000`)

```bash
cd futureforge-ui
npm install
npm run dev
```

Open **`http://localhost:3000`** in your browser.

---

## Verification

- **Backend Tests**:
  ```bash
  cd futureforge-ai && ./mvnw test
  ```
- **Frontend Type-Check & Build**:
  ```bash
  cd futureforge-ui && npx tsc -b && npm run build
  ```
