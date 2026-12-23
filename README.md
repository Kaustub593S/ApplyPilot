<div align="center">

# 🧭 ApplyPilot

**Track every application. Move it through a strict lifecycle. Keep your data yours.**

A secure, multi-user REST backend for managing job and internship applications, built with Java and Spring Boot. It pairs rotating-token authentication with a validated application state machine, and ships with CI, containers and Kubernetes manifests.

![Java](https://img.shields.io/badge/Java-25-ED8B00?style=for-the-badge&logo=openjdk&logoColor=white)
![Spring Boot](https://img.shields.io/badge/Spring_Boot-4-6DB33F?style=for-the-badge&logo=springboot&logoColor=white)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-16-4169E1?style=for-the-badge&logo=postgresql&logoColor=white)
![Docker](https://img.shields.io/badge/Docker-Multi--stage-2496ED?style=for-the-badge&logo=docker&logoColor=white)
![Kubernetes](https://img.shields.io/badge/Kubernetes-Ready-326CE5?style=for-the-badge&logo=kubernetes&logoColor=white)
![GitHub Actions](https://img.shields.io/badge/CI-GitHub_Actions-2088FF?style=for-the-badge&logo=githubactions&logoColor=white)
![Status](https://img.shields.io/badge/Status-In_Progress-F59E0B?style=for-the-badge)

[**Features**](#-features) · [**Architecture**](#-architecture) · [**Auth flow**](#-authentication-deep-dive) · [**Lifecycle**](#-the-application-lifecycle) · [**Quick start**](#-quick-start) · [**API**](#-api-reference) · [**Performance**](#-performance) · [**Roadmap**](#-roadmap)

<br/>

| 🔐 Token model | 🔁 Lifecycle | 🗄️ Schema | ⚡ Load test p95 |
| :---: | :---: | :---: | :---: |
| **Rotating refresh tokens** with reuse detection | **12 statuses**, validated transitions | **9 tables**, Flyway-managed | **4.78 ms** at 20 users, 0% errors |

<sub>Load-test numbers come from one local run against a single endpoint. See [Performance](#-performance) for the full context.</sub>

</div>

---

## ✨ Features

<table>
<tr>
<td width="50%" valign="top">

### 🔐 Security first
- Stateless **JWT** access tokens (15 min)
- **BCrypt** password hashing
- Refresh tokens (7 days) stored **only as hashes**
- **Rotation + reuse detection**: replaying an old token revokes every session for that user
- Every query is **scoped to the authenticated user**

</td>
<td width="50%" valign="top">

### 🔁 Correct by construction
- Application lifecycle enforced by a **state machine**
- Illegal jumps (for example `SAVED → OFFER`) are rejected
- Every change is written to an **event audit trail**
- Duplicate active applications for one job are blocked

</td>
</tr>
<tr>
<td width="50%" valign="top">

### 🗄️ Solid data layer
- **PostgreSQL 16** with **Flyway** versioned migrations
- Hibernate runs in `validate` mode, so the schema never drifts silently
- **Paginated, sortable, filterable** list endpoints
- Layered design with **MapStruct** DTO mapping

</td>
<td width="50%" valign="top">

### 🚢 Ready to ship
- **Multi-stage, non-root** Docker image
- `docker compose` for local dev, Kubernetes manifests for clusters
- Liveness and readiness probes via Spring Actuator
- **CI** builds, tests and builds the image on every push

</td>
</tr>
</table>

---

## 🏗️ Architecture

```mermaid
flowchart LR
    C([Client / Postman]) -->|HTTPS + Bearer JWT| F[JWT auth filter]
    F --> CT[Controllers]
    CT --> SV[Services]
    SV --> SM{{State machine}}
    SV --> MP[MapStruct mappers]
    SV --> RP[(Spring Data repositories)]
    RP --> DB[(PostgreSQL 16)]
    FW[Flyway migrations] -.->|versioned schema| DB
    CT --> EX[Global exception handler]

    classDef core fill:#0f766e,stroke:#14b8a6,color:#fff
    classDef store fill:#334155,stroke:#94a3b8,color:#fff
    class SV,SM core
    class DB,RP store
```

<details>
<summary><b>📦 Package layout</b></summary>

```text
src/main/java/com/applypilot/
├── config/        # SecurityConfig, ApplicationStateMachine, CurrentUser, token utilities
├── controller/    # Auth, Profile, Job, Application REST controllers
├── services/      # Business logic: AuthService, JwtService, ApplicationService, ...
├── repository/    # Spring Data JPA repositories (user-scoped finders)
├── entity/        # JPA entities
├── dto/           # Request and response records, grouped by feature
├── mapper/        # MapStruct mappers
├── enums/         # Status, EventType, Role
└── exceptions/    # Domain exceptions + GlobalExceptionHandler
```

Other top-level folders: `k8s/` (Kustomize manifests), `k6/` (load test and recorded results), `.github/workflows/` (CI).

</details>

---

## 🔐 Authentication deep dive

Short-lived access tokens limit damage if one leaks. Refresh tokens are **single-use**: each refresh retires the old token and issues a new one. If a retired token ever shows up again, the server treats it as theft and revokes **all** of that user's sessions.

```mermaid
sequenceDiagram
    autonumber
    actor U as User
    participant API as ApplyPilot API
    participant DB as PostgreSQL

    U->>API: POST /auth/login (email, password)
    API->>DB: Verify BCrypt hash
    API->>DB: Store SHA-256 hash of new refresh token
    API-->>U: accessToken (15 min) + refreshToken (7 days)

    U->>API: POST /auth/refresh (refreshToken)
    API->>DB: Look up by token hash
    alt Token valid and unused
        API->>DB: Mark old token revoked (rotation)
        API-->>U: New access + new refresh token
    else Token already revoked (replay)
        API->>DB: Revoke ALL sessions for this user
        API-->>U: 401 Invalid refresh token
    end
```

<details>
<summary><b>🧠 Why a replay still revokes sessions even though the request fails</b></summary>

The request ends with an exception, and a normal Spring transaction would roll back the revocation along with it. `AuthService.refresh` is annotated with `@Transactional(noRollbackFor = InvalidCredentialsException.class)` so the "revoke every session" write is committed even though the caller receives a `401`.

</details>

---

## 🔁 The application lifecycle

Applications move through a fixed set of states. The `ApplicationStateMachine` is the single source of truth for what is allowed, and every accepted move is recorded as an event.

```mermaid
stateDiagram-v2
    [*] --> SAVED
    SAVED --> ANALYZED
    SAVED --> ARCHIVED
    ANALYZED --> TAILORED
    ANALYZED --> ARCHIVED
    TAILORED --> READY_FOR_REVIEW
    TAILORED --> ARCHIVED
    READY_FOR_REVIEW --> APPLIED
    READY_FOR_REVIEW --> TAILORED
    READY_FOR_REVIEW --> FAILED
    FAILED --> READY_FOR_REVIEW
    FAILED --> ARCHIVED
    APPLIED --> INTERVIEW
    APPLIED --> REJECTED
    APPLIED --> GHOSTED
    INTERVIEW --> OFFER
    INTERVIEW --> REJECTED
    OFFER --> [*]
    REJECTED --> [*]
    GHOSTED --> [*]
    ARCHIVED --> [*]
```

<details>
<summary><b>🧪 Try an illegal transition</b></summary>

```bash
# SAVED -> OFFER is not allowed, so the API rejects it
curl -X PATCH http://localhost:8080/applications/<id>/status \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{"status": "OFFER"}'
```

The service calls `stateMachine.assertCanTransition(from, to)` and throws `IllegalStatusTransitionException`, which the global handler turns into a clean error response.

</details>

---

## 🗄️ Data model

```mermaid
erDiagram
    USERS ||--|| PROFILES : has
    PROFILES ||--o{ EXPERIENCES : lists
    PROFILES ||--o{ PROJECTS : lists
    USERS ||--o{ JOBS : saves
    USERS ||--o{ APPLICATIONS : owns
    USERS ||--o{ REFRESH_TOKENS : holds
    JOBS ||--o{ APPLICATIONS : "applied via"
    APPLICATIONS ||--o{ APPLICATION_EVENTS : logs
    APPLICATIONS ||--o{ GENERATED_ANSWERS : stores
```

All tables are created through versioned Flyway migrations in `src/main/resources/db/migration/`. Hibernate only **validates** the schema and never alters it.

---

## 🚀 Quick start

### Prerequisites
Java 25, Docker and Docker Compose. Maven is optional because the repo ships the Maven wrapper.

### 1. Configure the environment

Create a `.env` file in the project root (it is git-ignored, so never commit it):

```dotenv
POSTGRES_DB=applyPilot
POSTGRES_USER=applypilot
POSTGRES_PASSWORD=change-me
# Must be Base64. Generate one with:  openssl rand -base64 48
JWT_SECRET=paste-a-base64-secret-here
```

### 2. Pick how to run it

<details open>
<summary><b>🐳 Option A: everything in Docker</b></summary>

```bash
docker compose --profile full up --build
```

The API is available at `http://localhost:8080`. A plain `docker compose up` starts **only** PostgreSQL.

</details>

<details>
<summary><b>💻 Option B: database in Docker, API from your IDE or Maven</b></summary>

```bash
docker compose up -d          # PostgreSQL only
./mvnw spring-boot:run        # Windows: mvnw.cmd spring-boot:run
```

</details>

<details>
<summary><b>☸️ Option C: Kubernetes (kind, minikube or Docker Desktop)</b></summary>

```bash
docker build -t applypilot:0.1.0 .
kubectl apply -f k8s/namespace.yaml
kubectl create secret generic applypilot-secrets -n applypilot \
  --from-literal=POSTGRES_PASSWORD='pick-a-strong-password' \
  --from-literal=JWT_SECRET="$(openssl rand -base64 48)"
kubectl apply -k k8s/
kubectl port-forward -n applypilot svc/applypilot-api 8080:8080
```

This creates a PostgreSQL StatefulSet and **2 API replicas** with liveness and readiness probes. See [`k8s/README.md`](k8s/README.md) for troubleshooting.

</details>

### 3. Take it for a spin

```bash
# Register and log in (password: 8 to 72 characters)
curl -X POST localhost:8080/auth/register -H "Content-Type: application/json" \
  -d '{"email":"me@example.com","password":"StrongPass123"}'

curl -X POST localhost:8080/auth/login -H "Content-Type: application/json" \
  -d '{"email":"me@example.com","password":"StrongPass123"}'
# -> { "accessToken": "...", "refreshToken": "..." }

# Save a job, then start tracking an application for it
curl -X POST localhost:8080/jobs -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" \
  -d '{"company":"Acme","role":"Backend Intern","description":"Build APIs"}'

curl -X POST localhost:8080/applications -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" \
  -d '{"jobId":"<id-from-previous-response>"}'
```

Check `GET /actuator/health` to confirm the service is up. It is one of the only public endpoints.

---

## 📡 API reference

All endpoints except `/auth/**` and `/actuator/health` require `Authorization: Bearer <accessToken>`.

| Area | Method | Endpoint | Purpose |
| :-- | :--: | :-- | :-- |
| 🔐 Auth | `POST` | `/auth/register` | Create an account |
| | `POST` | `/auth/login` | Get an access and refresh token |
| | `POST` | `/auth/refresh` | Rotate the refresh token |
| | `POST` | `/auth/logout` | Revoke a refresh token |
| 💼 Jobs | `GET` | `/jobs` | List your saved jobs (paginated) |
| | `POST` | `/jobs` | Save a job |
| | `GET` | `/jobs/filter?company=&role=` | Filter your jobs |
| 📝 Applications | `POST` | `/applications` | Start tracking an application for a job |
| | `GET` | `/applications?status=` | List, optionally by status (paginated) |
| | `GET` | `/applications/{id}` | Detail with event history and answers |
| | `PATCH` | `/applications/{id}/status` | Move it along the lifecycle |
| 👤 Profile | `GET` | `/profile`, `/profile/experiences`, `/profile/projects` | Read your profile |
| | `PUT` | `/profile` | Update your profile |

<details>
<summary><b>📄 Pagination and sorting</b></summary>

List endpoints return Spring `Page` objects and accept the standard `page`, `size` and `sort` parameters, for example:

```text
GET /jobs?page=0&size=10&sort=createdAt,desc
```

</details>

---

## 🧪 Testing and CI

```bash
./mvnw verify
```

| Layer | What is covered |
| :-- | :-- |
| **Unit tests** | `AuthService` (wrong password, duplicate registration, successful login) and the `ApplicationStateMachine` (allowed moves, rejected moves, terminal states) |
| **Context test** | Spring application context loads against PostgreSQL via Testcontainers |
| **Load test** | `k6/load.js` with recorded results (below) |

```mermaid
flowchart LR
    P[Push / Pull request] --> B[Build + test with Maven]
    B --> R[Upload surefire reports]
    B --> D[Build Docker image]
    classDef good fill:#166534,stroke:#22c55e,color:#fff
    class D good
```

The Docker image build intentionally skips tests because the CI job has already run them (the tests need Docker for Testcontainers).

---

## ⚡ Performance

A [k6](https://k6.io) script ramps to **20 virtual users** over 30 seconds, holds for a minute, then ramps down. Each virtual user calls `GET /jobs` with a valid token. The pass criteria are an error rate below 1% and p95 latency below 300 ms.

| Deployment | Requests | Throughput | Avg | p95 | Errors |
| :-- | --: | --: | --: | --: | --: |
| 🐳 Docker Compose (1 instance) | 599,889 | ~5,958 req/s | 2.55 ms | **4.78 ms** | **0%** |
| ☸️ Kubernetes (2 replicas) | 285,474 | ~2,833 req/s | 5.48 ms | **9.16 ms** | **0%** |

> **Read these numbers carefully.** They are from one local run on a development machine, against a single read endpoint, with a freshly registered user (so the result sets are tiny). They show the service is stable under sustained concurrent load. They are not a production capacity benchmark. The Kubernetes run is slower mainly because of the extra network hops of a local cluster, not because of the replica count.

Reproduce it:

```bash
k6 run -e BASE=http://localhost:8080 k6/load.js
```

---

## 🧠 Design decisions

<details>
<summary><b>Why hash refresh tokens?</b></summary>

If the database leaks, stored hashes cannot be replayed as sessions. Only the client ever holds the raw token.

</details>

<details>
<summary><b>Why user-scoped finders instead of checking ownership afterwards?</b></summary>

Repository methods such as `findByIdAndUserId` fold ownership into the query itself. A resource that belongs to someone else behaves exactly like one that does not exist, so the API never reveals that it exists.

</details>

<details>
<summary><b>Why a state machine instead of free-form status updates?</b></summary>

A tracker is only useful if its history is trustworthy. Centralising the allowed transitions in one class makes the rules easy to test, easy to change, and impossible to bypass from a controller.

</details>

<details>
<summary><b>Why Flyway plus <code>ddl-auto: validate</code>?</b></summary>

Schema changes become reviewable, versioned files, and the app refuses to start if the entities and the database disagree.

</details>

<details>
<summary><b>Container choices</b></summary>

The image is built in two stages, runs as a **non-root numeric user** (so Kubernetes can verify `runAsNonRoot`), and sizes the JVM heap from the container's memory limit with `MaxRAMPercentage` rather than a fixed `-Xmx`. The server shuts down gracefully so in-flight requests can finish during a rollout.

</details>

---

## 🗺️ Roadmap

- [x] JWT auth with refresh-token rotation and reuse detection
- [x] User-scoped data access, pagination and filtering
- [x] Application lifecycle state machine with audit events
- [x] Flyway migrations, Docker image, Kubernetes manifests
- [x] CI pipeline and k6 load test
- [ ] Integration tests for refresh rotation and reuse detection
- [ ] Job analysis and resume tailoring (the schema already has fields for analysis results and generated answers)
- [ ] Autofill assistance with a manual fallback state
- [ ] OpenAPI / Swagger documentation
- [ ] Rate limiting on the auth endpoints

---

## 👤 Author

**Kaustub Gairola**, backend developer focused on secure Java services and AI agents.

[GitHub](https://github.com/Kaustub593S) · [LeetCode](https://leetcode.com/u/Kaus_theta/) · [Email](mailto:kaustubgairola@gmail.com)

<div align="center">
<sub>Built with Java, Spring Boot and a lot of curiosity about how real systems stay correct.</sub>
</div>
