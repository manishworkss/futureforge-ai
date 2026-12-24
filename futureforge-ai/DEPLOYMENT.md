# Deploying FutureForge AI Backend

This Spring Boot backend is built and tested against **Java 17 (LTS)** and **MySQL 8.x** with **Flyway `V1`–`V5`** schema migrations (`ddl-auto=validate` in production).

## 1. Prerequisites & Environment Variables

Copy `futureforge-ai/.env.example` or configure these variables in your runtime environment:

| Variable | Description |
| :--- | :--- |
| `SPRING_PROFILES_ACTIVE` | Set to `prod` in production (`flyway.enabled=true`, `ddl-auto=validate`, Swagger disabled) |
| `SPRING_DATASOURCE_URL` | JDBC MySQL 8.x URL (`jdbc:mysql://<host>:3306/<db>?...`) |
| `SPRING_DATASOURCE_USERNAME` | Database username |
| `SPRING_DATASOURCE_PASSWORD` | Database password |
| `JWT_SECRET` | Cryptographically random secret (>= 64 characters / 256+ bits) |
| `GROQ_API_URL` | OpenAI-compatible chat completions endpoint (default `https://api.groq.com/openai/v1/chat/completions`) |
| `GROQ_API_KEY` | LLM provider API key (`mlx-local` when targeting local MLX server) |
| `GROQ_MODEL` | LLM model identifier (default `openai/gpt-oss-120b`; `default_model` for `mlx_lm.server`) |
| `BREVO_API_KEY` | Primary HTTP transactional email API key for OTP, reset, and interview-invitation emails |
| `MAIL_USERNAME` / `MAIL_PASSWORD` | Optional SMTP fallback credentials if Brevo is omitted |
| `GOOGLE_CLIENT_ID` / `GOOGLE_CLIENT_SECRET` | Google OAuth2 credentials |
| `OAUTH2_REDIRECT_URI` | Frontend callback URL (e.g. `https://your-app.example.com/oauth2/redirect`) |
| `APP_PUBLIC_BASE_URL` | Public base URL embedded inside QR codes & certificate verification links |
| `CORS_ALLOWED_ORIGINS` | Comma-separated allowed frontend origins |
| `JOURNEY_STEP_PASS_THRESHOLD` | Mastery % required to unlock next step (`prod` env, default `95`) |
| `JOURNEY_FINAL_PASS_THRESHOLD` | Passing % for each final certification exam (`prod` env, default `85`) |
| `JOURNEY_FINAL_*_MAX_ATTEMPTS` | Attempt caps for Beginner / Intermediate / Advanced (`3` / `3` / `2`) |

---

## 2. Running Locally

```bash
cd futureforge-ai
./mvnw spring-boot:run
```

For production profile verification locally:
```bash
./mvnw clean package -DskipTests -B
java -Dspring.profiles.active=prod -jar target/futureforge-ai-1.0.0.jar
```

Verify health & live DB connectivity:
```bash
curl -fsS http://localhost:8080/api/health
```
Expected `200 OK` (returns `503` if MySQL is unreachable).

---

## 3. Running with Docker Compose

From the repository root:
```bash
docker compose up --build
```
Starts MySQL 8.0, `futureforge-ai` (`:8080`, `SPRING_PROFILES_ACTIVE=prod`), and `futureforge-ui` (`:3000`, Nginx SPA built with `VITE_API_URL`).
