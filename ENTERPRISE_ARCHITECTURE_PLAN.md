# FutureForge AI — Enterprise Server & Scalability Implementation Plan

This plan upgrades **FutureForge AI** (`futureforge-ai` + `futureforge-ui`) from a single-node setup to an enterprise-ready, horizontally scalable architecture.

---

## Phase 1: Server Hardening & API Protection (Implemented)
1. **Graceful Shutdown & HTTP Compression (`application-prod.yml`):**
   - Enable `server.shutdown: graceful` with a `30s` drain window (`spring.lifecycle.timeout-per-shutdown-phase: 30s`) so rolling deployments never drop active requests.
   - Enable `server.compression.enabled: true` for JSON/text responses (`≥ 1024` bytes).
2. **Enterprise Security Headers (`SecurityConfig.java`):**
   - Enforce `X-Content-Type-Options: nosniff`, `X-Frame-Options: DENY`, `Referrer-Policy: strict-origin-when-cross-origin`, and HSTS (`max-age=31536000; includeSubDomains`).
3. **API Rate Limiting (`RateLimitFilter.java`):**
   - Thread-safe sliding-window rate limiter protecting `/api/auth/**` (strict brute-force protection: `20 req/min/IP`) and `/api/**` (`120 req/min/IP`), returning HTTP `429` JSON responses with `X-RateLimit-Remaining`.
   - Configurable via `app.rate-limit.enabled` (so local/integration tests can toggle cleanly).

---

## Phase 2: Containerized Multi-Service Orchestration & UI Optimization (Implemented)
1. **Full-Stack Docker Compose (`docker-compose.yml`):**
   - **MySQL 8.0** with persistent volume and `mysqladmin ping` healthcheck.
   - **FutureForge AI (`futureforge-ai/Dockerfile`)** running with `SPRING_PROFILES_ACTIVE=prod` and `/api/health` readiness check.
   - **FutureForge UI (`futureforge-ui/Dockerfile` + `nginx.conf`)** serving the production Vite bundle behind Nginx with SPA fallback (`try_files $uri /index.html`), gzip compression, and immutable asset caching.
2. **Frontend Code-Splitting (`futureforge-ui/vite.config.ts`):**
   - Split vendor dependencies (`react-vendor`, `motion`, `ui-vendor`, `markdown`) via `build.rollupOptions.output.manualChunks` to eliminate the `> 500 kB` single-bundle warning and improve browser cache hit rates.

---

## Phase 3: Distributed Scale & Enterprise Moat (Next Infra Rollout)
1. **Distributed Cache & Queue (Redis):**
   - Replace in-memory rate-limit buckets with **Redis** (`Bucket4j` / Lua token bucket) so rate limits are shared across `N` backend replicas.
   - Cache RAG knowledge-base embeddings and generated domain roadmaps to cut LLM latency and token costs.
   - Offload PDF resume parsing, AI code evaluation, and PDF certificate rendering to async worker queues.
2. **Isolated Multi-Language Code Sandbox:**
   - Execute untrusted student code in ephemeral rootless containers (gVisor / Firecracker / Judge0) with strict CPU (`0.5 vCPU`), memory (`256 MB`), and zero-egress network policies.
3. **Multi-Tenant Campus & Recruiter RBAC:**
   - Partition cohorts and candidate pipelines by `organization_id` (`STUDENT`, `CAMPUS_ADMIN`, `RECRUITER`, `SUPER_ADMIN`) with cryptographic certificate verification URLs and audit trails.
4. **Database High Availability & CI/CD:**
   - Managed MySQL with read replicas for Recruiter Portal queries, automated Flyway migrations, and Prometheus/OpenTelemetry metrics.
