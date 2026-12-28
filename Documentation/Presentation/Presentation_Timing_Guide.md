# GreenCity — Validation 1 Oral Presentation & Q&A Guide

**Target Duration:** **10–12 minutes** (Strictly within the 10–15 min limit; leaves clean room for the live Git/IDE demo and 10-min Q&A).

---

## 1. Strict Timing & Speaker Allocation

| Time | Duration | Slide(s) | Speaker | Content Covered |
|---|---|---|---|---|
| `0:00 – 1:15` | 1m 15s | Slides 1–3 | **[Member 1]** | Topic, Problem Statement, Actors & Use Case Diagram (`E1`) |
| `1:15 – 2:30` | 1m 15s | Slides 4–5 | **[Member 2]** | Main Features, Core MVP vs Phase 2 Scope, MS Breakdown & DB Choices (`E1, E2, E3`) |
| `2:30 – 4:15` | 1m 45s | Slides 6–7 | **[Member 3]** | Global Architecture (Gateway, Eureka, Config Server, Keycloak, Docker, RabbitMQ) + Sync/Async & Fallbacks (`E3, E4`) |
| `4:15 – 5:15` | **≤ 1m 00s** | Slide 8 | **[Member 1]** | **Individual — MS1:** Entities, PostgreSQL choice, REST endpoints/codes, OpenFeign→MS5 + fallback (`I1, I2`) |
| `5:15 – 6:15` | **≤ 1m 00s** | Slide 9 | **[Member 2]** | **Individual — MS2:** Entities, PostgreSQL choice, availability endpoint, callers + fallback (`I1, I2`) |
| `6:15 – 7:15` | **≤ 1m 00s** | Slide 10 | **[Member 3]** | **Individual — MS3:** Entities, assignment ownership, REST endpoints, OpenFeign→MS4 + `PENDING_RESOURCES` fallback (`I1, I2`) |
| `7:15 – 8:15` | **≤ 1m 00s** | Slide 11 | **[Member 4]** | **Individual — MS4:** Entities, MySQL row-locking choice, reservation `409 Conflict`, `TaskCompleted` listener (`I1, I2`) |
| `8:15 – 9:15` | **≤ 1m 00s** | Slide 12 | **[Designated Member — e.g. Member 4 or 1]** | **Shared Common MS5:** FastAPI + MongoDB choice, Top-3 ranking, MS2/MS3 calls + `503`/degraded fallback (`I1, I2`) |
| `9:15 – 10:45` | 1m 30s | Slide 13 | **[Member 4]** | Tech Stack summary, Git Repo layout, GitHub Projects board, Schedule & Risks (`E5, E6`) |
| **Total** | **10m 45s** | | | **Followed by 2-min live Git/IDE check + 10-min Q&A** |

> **Rule Check:** Every student presents **their own** microservice in **≤ 1 minute**, group slides are shared across all 4 members, and **only 1 member** presents the common MS5 service.

---

## 2. Live Repo & Code Demo Checklist (I3)

During the quick repository check, keep these tabs ready:
1. Public GitHub repo (`Backend/`, `Frontend/`, `Documentation/`, `README.md`, teacher listed as collaborator, commits from all 4 students).
2. GitHub Projects Kanban board showing issues assigned to each member.
3. Terminal / IDE showing `mvn test` passing and each service booting on its port (`8081`–`8084` `/hello` and `/swagger-ui.html`, plus MS5 `:8085`).

---

## 3. Criterion I4 — Rapid Q&A Prep (10-Minute Discussion)

Every member must be ready to answer these independently:

1. **Why 5 microservices instead of a monolith? (Bounded Context)**  
   Each service matches an independent business capability with distinct change rates and ownership (Citizens/Complaints, HR, Field Execution, Physical Resources, AI Scoring).
2. **Why can't `Task` in MS3 have a `@ManyToOne` to `Employee` in MS2 or `Complaint` in MS1?**  
   Database-per-Service isolation prevents hidden schema coupling. Cross-service IDs are plain `Long` fields resolved via OpenFeign REST or RabbitMQ events.
3. **Why different databases (PostgreSQL, MySQL, MongoDB, H2)?**  
   PostgreSQL fits complex relational & geospatial-ready workflows (MS1–MS3); MySQL InnoDB handles transactional reservation locking & stock (MS4); MongoDB stores schema-flexible AI scores/explanations/feedback (MS5); H2 enables fast standalone tests and Validation 1 boot.
4. **What is the role of API Gateway vs. Eureka vs. Config Server vs. Keycloak?**  
   - **Keycloak:** Issues signed OIDC JWTs (`CITIZEN`, `ADMIN`, `EMPLOYEE`).
   - **API Gateway:** Single entry point; validates JWT signatures via JWK and routes `/api/v1/...` to `lb://SERVICE-NAME`.
   - **Eureka:** Service registry so services discover each other dynamically without hardcoded IPs.
   - **Config Server:** Externalizes centralized configuration (`Backend/config-server/src/main/resources/configurations/`) across environments.
5. **When do you use OpenFeign (sync) vs. RabbitMQ (async)?**  
   - **OpenFeign (Sync):** Caller needs an immediate decision (`MS1 → MS5` ranking, `MS3 → MS4` reservation conflict check `201`/`409`).
   - **RabbitMQ (Async):** Fire-and-forget state reactions (`ComplaintValidated`, `TaskAssigned`, `TaskCompleted`) with DLX/DLQ and idempotent consumers.
6. **What happens if a downstream service is down?**  
   - MS5 down → MS1 validation succeeds with `recommendationFallback=true` (manual assignment).
   - MS4 down → MS3 creates task as `PENDING_RESOURCES` and retries rather than failing assignment.
   - MS2 down → MS5 returns `503` (never invents employee availability).
