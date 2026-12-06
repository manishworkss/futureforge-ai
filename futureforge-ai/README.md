# FutureForge AI — Backend

Spring Boot 3.3.5 REST API powering FutureForge AI's authentication, resume parsing, Groq Cloud AI orchestration, assessment grading, roadmap generation, and PDF career report exports.

## Tech Stack

- **Java 17** + **Spring Boot 3.3.5**
- **MySQL 8** (production/local) & **H2** (test profile)
- **Spring Security** + JWT (`jjwt 0.12.6`) + **Google OAuth2**
- **Groq Cloud API** (`openai/gpt-oss-120b` default, JSON mode supported)
- **Apache PDFBox 3** & **iText 8.0.5** for resume extraction and PDF report generation
- **Springdoc OpenAPI (`2.6.0`)** for Swagger UI

## Prerequisites

- Java 17+
- MySQL 8.x running on `localhost:3306`
- Groq API key ([Get one here](https://console.groq.com))

## Quick Start

### 1. Configure Secrets Safely

Never place real credentials inside `application.yml` or `application-prod.yml`. Copy `.env.example` to `.env` (gitignored):

```bash
cd futureforge-ai
cp .env.example .env
```

Fill in `SPRING_DATASOURCE_*`, `JWT_SECRET`, `GROQ_API_KEY`, and optional `GOOGLE_CLIENT_*` / `MAIL_*` / `BREVO_API_KEY` inside `.env`.

### 2. Create MySQL Database

```bash
mysql -u root -p -e "CREATE DATABASE IF NOT EXISTS futureforge_db;"
```

### 3. Run the Application

```bash
./mvnw spring-boot:run
```

The server starts at `http://localhost:8080`. Swagger UI is available at `http://localhost:8080/swagger-ui.html`.

### 4. Run Tests

```bash
./mvnw test
```

*(Live Groq integration tests execute when a valid `GROQ_API_KEY` is configured and skip cleanly otherwise.)*

## API Endpoints

### Health (`/health`, `/api/health`)
| Method | Endpoint | Description |
|--------|----------|-------------|
| GET | `/`, `/health`, `/api/health` | Service health check (`200 OK`) |

### Authentication (`/api/auth`)
| Method | Endpoint | Description |
|--------|----------|-------------|
| POST | `/api/auth/send-otp` | Send verification OTP to email |
| POST | `/api/auth/verify-otp` | Verify OTP and complete registration |
| POST | `/api/auth/login` | Login and issue JWT access/refresh tokens |
| GET | `/api/auth/me` | Get current authenticated user info |

### Profile (`/api/profile`)
| Method | Endpoint | Description |
|--------|----------|-------------|
| GET | `/api/profile` | Get user profile |
| PUT | `/api/profile` | Create or update profile (skills, interests, goals) |
| POST | `/api/profile/upload-resume` | Parse uploaded PDF resume into profile JSON |

### Domain Recommendation (`/api/domains`)
| Method | Endpoint | Description |
|--------|----------|-------------|
| POST | `/api/domains/recommend` | Generate AI domain recommendations |
| GET | `/api/domains/latest` | Get latest domain recommendations |

### Career Analysis (`/api/career`)
| Method | Endpoint | Description |
|--------|----------|-------------|
| POST | `/api/career/analyze` | Run AI career gap analysis |
| GET | `/api/career/analyses` | List past career analyses |
| GET | `/api/career/analyses/{id}` | Get specific analysis details |

### Assessment (`/api/assessment`)
| Method | Endpoint | Description |
|--------|----------|-------------|
| GET | `/api/assessment/generate` | Generate MCQ & coding diagnostic test |
| POST | `/api/assessment/submit` | Grade submission securely via signed assessment token |
| POST | `/api/assessment/evaluate-code` | Evaluate coding solution using AI |

### Roadmaps (`/api/roadmaps`)
| Method | Endpoint | Description |
|--------|----------|-------------|
| POST | `/api/roadmaps/generate` | Generate AI milestone roadmap |
| GET | `/api/roadmaps` | List user roadmaps |
| GET | `/api/roadmaps/{id}` | Get roadmap details |
| PATCH | `/api/roadmaps/{id}/milestones/{milestoneId}` | Toggle milestone completion status |
| DELETE | `/api/roadmaps/{id}` | Delete roadmap |

### AI Chat (`/api/chat`)
| Method | Endpoint | Description |
|--------|----------|-------------|
| POST | `/api/chat/send` | Send message to Oracle AI mentor |
| GET | `/api/chat/sessions` | List chat sessions |
| GET | `/api/chat/sessions/{id}/messages` | Get session message history |
| DELETE | `/api/chat/sessions/{id}` | Delete a chat session |
| DELETE | `/api/chat/clear` | Clear chat history |

### Export & Feedback
| Method | Endpoint | Description |
|--------|----------|-------------|
| GET | `/api/export/career-report` | Download formatted PDF career report |
| POST | `/api/feedback` | Submit user feedback rating & comments |

## Project Structure

```text
src/main/java/com/futureforge/ai/
├── config/          # Security, CORS, JWT filter, Groq WebClient
├── controller/      # REST controllers
├── dto/
│   ├── request/     # Validated incoming DTOs
│   └── response/    # Structured outgoing DTOs & API wrapper
├── entity/          # JPA entities & enums
├── exception/       # Custom exceptions + global handler
├── repository/      # Spring Data JPA repositories
├── security/oauth2/ # Google OAuth2 user mapping & handlers
├── service/         # Business logic, AI orchestration, PDF, Email, JWT
└── util/            # Cookie serialization helpers
```
