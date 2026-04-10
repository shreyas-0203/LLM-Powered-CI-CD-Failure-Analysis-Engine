### LLM-Powered Jenkins Build Failure Analyst

> **Jenkins build fails → webhook hits your API → log cleaned → LLM analyzes it → root cause + fix stored in DB → Kafka event fired → developer sees it on dashboard**

Built with **Spring Boot 3.2 · Spring AI · Ollama (llama3.2) · PGVector RAG · Apache Kafka · JWT Security · Thymeleaf UI**

---

## What Problem Does This Solve?

When Jenkins builds fail, developers waste hours reading long console logs to find the root cause. This platform automates that entire process using a local LLM — no API keys, no cloud costs, runs entirely on your machine.

**Before:** Developer opens Jenkins → scrolls through 2000 lines of logs → tries to find the error → googles it → figures out a fix → 45 minutes gone.

**After:** Build fails → webhook fires → Ollama reads the log → root cause + fix appear on the dashboard in under 90 seconds.

---

## Architecture

```
Jenkins Build Failure
        │
        ▼
POST /api/webhook/jenkins          ← WebhookController (returns 202 immediately)
        │
        ▼
BuildAnalysisOrchestrator          ← @Async thread pool (non-blocking)
        │
        ├── JenkinsLogFetcherService    → Jenkins REST API (Basic Auth)
        │
        ├── LogCleanerService           → Strip ANSI, extract ERRORs, truncate
        │
        ├── RagService.search()         → PGVector cosine similarity search
        │       │
        │       ├── HIGH MATCH (>80%)   → Skip LLM, reuse past answer
        │       ├── PARTIAL (50-80%)    → LLM call with past context injected
        │       └── NO MATCH (<50%)     → Standard LLM call
        │
        ├── LlmAnalysisService          → Ollama llama3.2 via Spring AI ChatClient
        │       └── Returns JSON: failureType, rootCause, suggestedFix, severity
        │
        ├── PostgreSQL save             → BuildRecord + BuildAnalysis entities
        │
        ├── RagService.store()          → Embed + store in PGVector (nomic-embed-text)
        │
        └── Kafka publish               → topic: build-failure-analyzed
                │
                └── BuildFailureConsumer → Log alert (HIGH/CRITICAL = immediate warning)

Developer opens: http://localhost:8090/ui/dashboard
```

---

## Tech Stack

| Layer | Technology |
|---|---|
| Backend | Spring Boot 3.2, Spring AI 1.0.0-M6 |
| LLM | Ollama + llama3.2 (local, free) |
| Embeddings | Ollama + nomic-embed-text |
| RAG Store | PostgreSQL + PGVector extension |
| Database | PostgreSQL 15 |
| Messaging | Apache Kafka (KRaft mode, no Zookeeper) |
| Security | Spring Security + JWT (jjwt 0.12.3) |
| UI | Thymeleaf + custom dark dashboard |
| Build | Maven 3.9, Java 19 |
| Infrastructure | Docker Compose |

---

## Project Structure

```
src/main/java/com/shreyas/cicd_intelligence_platform/
├── config/
│   ├── AsyncConfig.java          # ThreadPoolTaskExecutor (3 core, 5 max, 100 queue)
│   └── SecurityConfig.java       # JWT filter chain, stateless session
├── controller/
│   ├── WebhookController.java    # POST /api/webhook/jenkins
│   ├── AuthController.java       # POST /auth/register, /auth/login
│   ├── BuildController.java      # GET /api/builds, /api/builds/{id}/analysis
│   └── UiController.java         # Thymeleaf pages: /ui/dashboard, /ui/builds/{id}
├── service/
│   ├── BuildAnalysisOrchestrator.java  # Pipeline coordinator (@Async)
│   ├── JenkinsLogFetcherService.java   # Jenkins REST API caller
│   ├── LogCleanerService.java          # ANSI stripper, noise remover
│   ├── LlmAnalysisService.java         # Spring AI ChatClient → Ollama
│   ├── RagService.java                 # PGVector search + embed storage
│   └── AuthService.java                # BCrypt + JWT generation
├── kafka/
│   ├── BuildFailureProducer.java       # Publishes to build-failure-analyzed topic
│   └── BuildFailureConsumer.java       # Consumes + logs alerts
├── entity/
│   ├── BuildRecord.java          # build_records table
│   ├── BuildAnalysis.java        # build_analyses table
│   └── User.java                 # users table
├── dto/
│   ├── JenkinsWebhookPayload.java
│   ├── BuildAnalysisResponse.java
│   └── LoginRequest.java / AuthResponse.java
└── security/
    ├── JwtUtil.java              # Token generation + validation
    ├── JwtAuthFilter.java        # Per-request filter
    └── UserDetailsServiceImpl.java
```

---

## Getting Started

### Prerequisites

- Java 19+
- Maven 3.9+
- Docker Desktop
- [Ollama](https://ollama.com) installed

### 1 — Pull Ollama Models

```bash
ollama pull llama3.2
ollama pull nomic-embed-text
```

### 2 — Start Infrastructure

```bash
docker compose up -d postgres kafka
docker ps   # verify both containers are running
```

### 3 — Run the Application

```bash
# In IntelliJ: click Run
# OR from terminal:
mvn spring-boot:run
```

Wait for:
```
Started CicdIntelligencePlatformApplication in X seconds
```

### 4 — Open the Dashboard

```
http://localhost:8090/ui/login
```

Login: `admin` / `admin123`

---

## API Reference

### Auth

```bash
# Register
POST /auth/register?username=admin&password=admin123&role=ADMIN

# Login
POST /auth/login
Body: {"username": "admin", "password": "admin123"}
Response: {"token": "eyJ...", "username": "admin", "role": "ADMIN"}
```

### Trigger a Build Analysis

```bash
curl -X POST http://localhost:8090/api/webhook/jenkins \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer YOUR_TOKEN" \
  -d '{
    "jobName": "FCR11-CONS-UAT",
    "buildNumber": 401,
    "status": "FAILURE",
    "branch": "main",
    "triggeredBy": "admin",
    "durationMs": 45000,
    "logUrl": "http://localhost:8080/job/FCR11-CONS-UAT/401/consoleText"
  }'

# Response: "Build #401 queued for analysis"
# Wait 60-90 seconds for Ollama to process
```

### Get Analysis Result

```bash
curl -X GET http://localhost:8090/api/builds/1/analysis \
  -H "Authorization: Bearer YOUR_TOKEN"
```

---

## RAG Pipeline — How It Works

The system gets smarter with every build it analyzes.

**First build of a failure type** → `RAG: NO MATCH` → LLM analyzes from scratch → result embedded into PGVector

**Second similar build** → `RAG: PARTIAL MATCH (score ~0.6)` → past context injected into LLM prompt → LLM gives more accurate answer

**Third+ similar build** → `RAG: HIGH MATCH (score >0.8)` → **LLM call skipped entirely** → past answer reused instantly

Watch for this in the logs:
```
RAG NO MATCH    — fresh LLM call
RAG PARTIAL MATCH — enriching LLM prompt with past context
RAG HIGH MATCH  — skipping LLM, reusing cached answer
```

---

## LLM Prompt Design

The system uses a carefully engineered system prompt with:
- Strict JSON output format (no markdown, no prose)
- Temperature 0.1 (consistent, deterministic output)
- Few-shot examples for Oracle ORA- errors and compilation failures
- Severity rules (CRITICAL / HIGH / MEDIUM / LOW)
- Confidence score (0–100) returned by the model

Sample LLM output:
```json
{
  "failureType": "COMPILATION",
  "rootCause": "UserService class not found — missing import or bean not defined",
  "affectedComponent": "UserController.java line 45",
  "stackTraceSummary": "Cannot find symbol at UserController:45, Caused by: NullPointerException",
  "suggestedFix": "1. Check UserService import. 2. Verify @Service annotation present.",
  "severity": "HIGH",
  "confidenceScore": 92,
  "llmParsedSuccessfully": true
}
```

---

## Database Schema

```sql
-- Build records from Jenkins webhooks
build_records (id, job_name, build_number, status, branch,
               triggered_by, duration_ms, raw_log_snippet, created_at)

-- LLM analysis results
build_analyses (id, build_record_id, failure_type, root_cause,
                affected_component, stack_trace_summary, suggested_fix,
                severity, confidence_score, llm_parsed_successfully, analyzed_at)

-- RAG embeddings (PGVector)
vector_store (id, content, metadata, embedding vector(768))

-- Users
users (id, username, password, role)
```

---

## Kafka Events

**Topic:** `build-failure-analyzed`

**Payload:**
```json
{
  "buildId": 7,
  "jobName": "FCR11-CONS-UAT",
  "severity": "HIGH",
  "rootCause": "Missing oracle.jdbc driver dependency",
  "fix": "Add oracle.jdbc to classpath and verify DB connection settings"
}
```

HIGH and CRITICAL severity triggers an immediate warning log:
```
🚨 HIGH PRIORITY ALERT — FCR11-CONS-UAT needs immediate attention!
```

---

## Ports Reference

| Service | Port |
|---|---|
| Spring Boot App | 8090 |
| PostgreSQL | 5432 |
| Kafka | 9092 |
| Ollama | 11434 |

---

## Useful Commands

```bash
# Check all builds in DB
docker exec -it cicd-intelligence-platform-postgres-1 \
  psql -U postgres -d cicddb \
  -c "SELECT id, job_name, build_number, status FROM build_records ORDER BY id DESC LIMIT 5;"

# Check LLM analyses
docker exec -it cicd-intelligence-platform-postgres-1 \
  psql -U postgres -d cicddb \
  -c "SELECT id, failure_type, severity, confidence_score FROM build_analyses ORDER BY id DESC LIMIT 5;"

# Check RAG vector count
docker exec -it cicd-intelligence-platform-postgres-1 \
  psql -U postgres -d cicddb \
  -c "SELECT COUNT(*) FROM vector_store;"

# Fresh start (wipe all data)
docker exec -it cicd-intelligence-platform-postgres-1 \
  psql -U postgres -d cicddb \
  -c "TRUNCATE build_analyses, build_records, vector_store RESTART IDENTITY CASCADE;"

# Health check
curl http://localhost:8090/actuator/health
```

---

## What I Built — Resume Bullet

> Built an LLM-powered CI/CD intelligence platform integrating Jenkins REST API with Spring AI (Ollama/llama3.2) — automated build failure root cause analysis using RAG with PGVector for similarity-based answer reuse, prompt-engineered structured JSON outputs, Kafka event-driven notifications, and JWT-secured REST APIs with a Thymeleaf dashboard; reduces mean time to root cause by ~80% compared to manual log reading.

---

## Future Enhancements (Phase 2 Ideas)

- Slack/Teams webhook notifications for CRITICAL failures
- Trend analytics — which jobs fail most, failure type breakdown over time  
- Multi-LLM support (swap Ollama for OpenAI/Anthropic via config flag)
- GitHub Actions / GitLab CI webhook support alongside Jenkins
- Email digest for LOW/MEDIUM severity failures

---

*Built with Spring Boot 3.2 · Spring AI · Ollama · PGVector · Kafka · JWT · Thymeleaf*
