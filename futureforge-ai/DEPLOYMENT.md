# Deploying FutureForge AI Backend

This Spring Boot backend is built and tested against **Java 17 (LTS)** and **MySQL 8.x** with **Flyway** schema migrations (`ddl-auto=validate` in production).

## 1. Prerequisites & Environment Variables

Copy `futureforge-ai/.env.example` or configure these variables in your runtime environment:

| Variable | Description |
| :--- | :--- |
| `SPRING_PROFILES_ACTIVE` | Set to `prod` in production (`flyway.enabled=true`, `ddl-auto=validate`, Swagger disabled) |
| `SPRING_DATASOURCE_URL` | JDBC MySQL 8.x URL (`jdbc:mysql://<host>:3306/<db>?...`) |
| `SPRING_DATASOURCE_USERNAME` | Database username |
| `SPRING_DATASOURCE_PASSWORD` | Database password |
| `JWT_SECRET` | Cryptographically random secret (>= 64 characters / 256+ bits) |
| `GROQ_API_KEY` | Groq LLM API key |
| `GROQ_MODEL` | LLM model identifier (default `openai/gpt-oss-120b`) |
| `BREVO_API_KEY` | Primary HTTP transactional email API key for OTP / reset delivery |
| `MAIL_USERNAME` / `MAIL_PASSWORD` | Optional SMTP fallback credentials if Brevo is omitted |
| `GOOGLE_CLIENT_ID` / `GOOGLE_CLIENT_SECRET` | Google OAuth2 credentials |
| `OAUTH2_REDIRECT_URI` | Frontend callback URL (e.g. `https://your-app.vercel.app/oauth2/redirect`) |
| `CORS_ALLOWED_ORIGINS` | Comma-separated allowed frontend origins |

---

## 2. Running Locally

```bash
cd futureforge-ai
./mvnw spring-boot:run
```

For production verification locally:
```bash
./mvnw clean package -DskipTests -B
java -Dspring.profiles.active=prod -jar target/futureforge-ai-1.0.0.jar
```

Verify health & live DB connectivity:
```bash
curl -fsS http://localhost:8080/health
```
Expected `200 OK`: `{"status":"UP","database":"UP","service":"FutureForge AI Backend","timestamp":...}` (returns `503` if MySQL is unreachable).

---

## 3. Deploying with Docker (Render / Cloud Run / VPS)

```bash
docker build -t futureforge-ai:latest ./futureforge-ai
docker run -p 8080:8080 --env-file futureforge-ai/.env -e SPRING_PROFILES_ACTIVE=prod futureforge-ai:latest
```

Ensure **Root Directory** is configured to `futureforge-ai` when deploying via platform Dockerfiles.
