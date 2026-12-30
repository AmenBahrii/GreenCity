# GreenCity — Validation 1 (Checkpoint 1) Master To-Do List

This checklist maps every requirement from the **AWD Required Deliverables** and **Evaluation Grid (20 pts: 12 Team + 8 Individual)** so nothing is missed before Session 4.

---

## Legend
- `[x]` Generated / scaffolded locally in this workspace
- `[ ]` Team action required (personal details, customization, live demo prep, GitHub/Blackboard)

---

## Phase 1 — Repository Setup & Team Organization (E5, I3)
- [x] Create required top-level structure (`Backend/`, `Frontend/`, `Documentation/Diagrams/`, `Documentation/Presentation/`, `Documentation/Technical-Document/`, `README.md`, `.gitignore`)
- [ ] **Check repository naming rule with teacher:** Confirm whether `AmenBahrii/GreenCity` is accepted or rename repo on GitHub to `greencity-<class>-<group>` (e.g., `greencity-4dasi2-g1`)
- [ ] **Verify repo is public** and **add the teacher as a collaborator** on GitHub (`Settings -> Collaborators`)
- [ ] **Set up Project Management tool** (e.g., GitHub Projects / Jira / Trello): create backlog issues for MS1–MS5 + Infra + Frontend, assign each to its owner, and capture a screenshot/link for the slides and technical doc
- [ ] **Commit ownership rule (CRITICAL for E5 & I3):** Do **NOT** push everything from one GitHub account! Distribute commits so:
  - Member 1 pushes `ms1-citizen-complaint` + their docs/diagrams/frontend slices
  - Member 2 pushes `ms2-human-resources` + their docs/diagrams/frontend slices
  - Member 3 pushes `ms3-field-operations` + their docs/diagrams/frontend slices
  - Member 4 pushes `ms4-municipal-resources` + their docs/diagrams/frontend slices
  - **All 4 members** contribute commits to `ms5-ai-recommendation`, `Backend/` infra, and `Documentation/`

---

## Phase 2 — Topic, Functional Analysis & Architecture Fixes (E1, E2, E3, E4)
- [x] Write formal Problem Statement, Objectives, 3 Actors (`Citizen`, `Administrator` limited to their own city, `Municipal Employee`), and Priority Scenario
- [x] Separate **Core MVP** (`MS1`–`MS4` + `MS5` Top-3 Employee Recommendation) from **Phase 2 / Optional** (`MS5` image classification & priority prediction)
- [x] Choose & justify dedicated DB per microservice:
  - `MS1` Citizen & Complaint → **PostgreSQL 16**
  - `MS2` Human Resources → **PostgreSQL 16**
  - `MS3` Field Operations → **PostgreSQL 16**
  - `MS4` Municipal Resources → **MySQL 8**
  - `MS5` Shared AI Recommendation → **MongoDB 7**
  - *(Plus `H2` local/test profile for standalone boot & unit tests)*
- [x] Include all required E4 components: **Frontend (Angular)**, **API Gateway**, **Eureka Server**, **Spring Cloud Config Server**, **Keycloak**, **MS1–MS5**, **5 isolated DBs**, **RabbitMQ**, **Docker Compose**
- [x] Fix spec inconsistencies:
  - Added missing `cityId` (MS1) and `taskOutcome` (MS3) to external-reference table; removed non-existent `MS1.employeeId`
  - Unified validation → task creation → MS5 recommendation → assignment flow (`MS1` emits `ComplaintValidated` → `MS3` creates pending task → Admin gets `MS5` Top-3 & confirms assignment on `MS3` → `MS3` emits `TaskAssigned`)
  - Clarified `MS3 → MS4` resource reservation as synchronous **OpenFeign** (immediate conflict check `201`/`409`) + `ResourceReserved` async notification event
- [ ] Replace `[Member 1..4 Name]` placeholders in `README.md`, `Documentation/`, and `Presentation/` with real student names and exact MS assignments

---

## Phase 3 — Diagrams (`Documentation/Diagrams/`) (E1, E2, E3, E4, I1, I2)
- [x] **Overall Technical Architecture Diagram** (`global-architecture.svg` / `.png` + editable `.drawio` / HTML source) showing Frontend, API Gateway, Keycloak, Eureka, Config Server, MS1–MS5, 5 DBs, RabbitMQ, Docker Compose network, ports, and protocol legend
- [x] **Use Case Diagram** (`use-case-diagram.png`) covering Citizen, Administrator, Municipal Employee, and AI Recommendation interactions
- [x] **Per-Domain Class / Bounded-Context Diagram** (`bounded-context-class-diagram.png`) with colored microservice frames, local associations, enum definitions, DBs, and dashed cross-service ID/event links (zero cross-service `@ManyToOne`)
- [x] **End-to-End Sequence Diagram** (`sequence-workflow.png`) showing both **Synchronous (OpenFeign)** and **Asynchronous (RabbitMQ)** paths + **Failure / Fallback path**
- [ ] Review all diagrams as a team (and optionally fine-tune layout in draw.io if desired) before exporting final slides

---

## Phase 4 — Individual Microservice Contracts & Failure Scenarios (I1, I2)
- [x] Define complete **REST API endpoint tables** (URIs, HTTP methods, DTO summary, HTTP status codes `200/201/204/400/401/403/404/409/503`) for **MS1, MS2, MS3, MS4, and MS5**
- [x] Define complete **RabbitMQ Event Catalog** (`ComplaintValidated`, `TaskAssigned`, `TaskStarted`, `TaskCompleted`, `ResourceReserved`, DLX/DLQ, idempotency key)
- [x] Define **Service Unavailability / Fallback Behavior** for every cross-service dependency (Resilience4j fallbacks for MS1→MS5, MS3→MS4, MS5→MS2/MS3)
- [ ] **Individual Mastery Check:** Each student must memorize and be ready to explain in ≤1 minute:
  - Their service's entities, enums, DB choice + justification
  - Their main REST endpoints + status codes
  - Who calls them, whom they call, sync vs. async reason, and what happens if the downstream service is down

---

## Phase 5 — Technical Document (`Documentation/Technical-Document/`) (E5, Deliverables PDF)
- [x] Draft comprehensive **LaTeX technical document** (`GreenCity_Technical_Document.tex`) + Markdown version (`GreenCity_Technical_Document.md`) containing all required sections (Topic, Actors, Features, Microservices Breakdown, DB choices, UML/Data Models, API Contracts, Sync/Async & Fallbacks, Security/Keycloak, Tech Stack, Git/PM, Schedule, Risks)
- [ ] Fill in real **Member names**, **GitHub repo URL**, **GitHub Projects screenshot**, and **Provisional Schedule dates**
- [ ] Compile `GreenCity_Technical_Document.tex` (e.g., on Overleaf) to PDF **or** generate `GreenCity_Technical_Document.pdf` / `.docx` and place the final compiled file inside `Documentation/Technical-Document/`

---

## Phase 6 — Compiling & Runnable Skeletons (`Backend/` & `Frontend/`) (E4, E5, I3)
- [x] `Backend/eureka-server/` — Spring Cloud Netflix Eureka Server (`:8761`)
- [x] `Backend/config-server/` (configuration in `src/main/resources/configurations/`) — Spring Cloud Config Server (`:8888`)
- [x] `Backend/api-gateway/` — Spring Cloud Gateway (`:8080`) with routes for MS1–MS5
- [x] `Backend/microservices/ms1-citizen-complaint/` (`:8081`) — Spring Boot skeleton + `/hello` + Swagger + packages + tests
- [x] `Backend/microservices/ms2-human-resources/` (`:8082`) — Spring Boot skeleton + `/hello` + Swagger + packages + tests
- [x] `Backend/microservices/ms3-field-operations/` (`:8083`) — Spring Boot skeleton + `/hello` + Swagger + packages + tests
- [x] `Backend/microservices/ms4-municipal-resources/` (`:8084`) — Spring Boot skeleton + `/hello` + Swagger + packages + tests
- [x] `Backend/microservices/ms5-ai-recommendation/` (`:8085`) — Python/FastAPI skeleton + `/hello` + `/docs` + Pydantic stubs
- [x] `Backend/docker-compose.yml` — Full stack definition (Postgres x3, MySQL, MongoDB, RabbitMQ, Keycloak, Config, Eureka, Gateway, MS1–MS5, Frontend)
- [x] `Documentation/keycloak/greencity-realm.json` & `Documentation/GreenCity.postman_collection.json` — Realm roles (`CITIZEN`, `ADMIN`, `EMPLOYEE`) + smoke test collection
- [x] `Frontend/` — Angular 19/20 project skeleton (`package.json`, `Dockerfile`, `nginx.conf`, Keycloak login, role guards and menus, feature shells for Complaints, HR, Operations, Resources, AI Recommendations)
- [x] Verified `mvn test` passing across `MS1`–`MS4` (context + MockMvc `/hello`), plus MS5 Python syntax (`py_compile`)
- [ ] Run and verify locally before defense that **each member's microservice compiles and starts cleanly** on their laptop for the live Git/IDE demo

### Main flow (built and tested)
- [x] Report with photos → validate → top 3 → assign → reserve → start → evidence → verify → resolved, with screens for the 3 roles
- [x] RabbitMQ events with outbox, dead letter queues and repeat-safe consumers
- [x] Tested with MS2, MS3, MS4, MS5 and RabbitMQ unavailable one at a time
- [x] Rest of the class diagram: attendance, leave, stock, bins, maintenance, indicators, operation records, with screens
- [ ] Update the `.tex`/`.pdf` technical document, class and use case diagrams, and slides to the finished code

---

## Phase 7 — Presentation & Defense Prep (`Documentation/Presentation/`) (E6, I4)
- [x] Create **Session 4 Presentation Deck** (`Documentation/Presentation/GreenCity_Validation1_Slides.html` & `.pdf`) + Speaker Script & Timing Sheet (`Presentation_Timing_Guide.md`)
- [ ] Update slide 1, team table, and presenter names
- [ ] Assign **1 designated presenter for MS5** (shared microservice)
- [ ] Rehearse the **10–12 minute presentation** with a timer (**strictly ≤ 1 min per student** for their individual MS part!)
- [ ] Practice the **10-minute Q&A** (`I4`): every member must accurately explain:
  1. Bounded Context & why no cross-service `@ManyToOne`
  2. Database-per-Service & polyglot choice justifications
  3. API Gateway + Eureka + Config Server + Keycloak JWT flow
  4. Synchronous (OpenFeign + Resilience4j fallback) vs. Asynchronous (RabbitMQ + DLQ + idempotency)

---

## Phase 8 — Blackboard Submission (One Team Member)
- [ ] Verify public GitHub repo link works in an incognito browser & teacher is added as collaborator
- [ ] Confirm `Documentation/Presentation/`, `Documentation/Diagrams/`, `Documentation/Technical-Document/`, `Backend/`, `Frontend/`, and `README.md` are all pushed to `main`
- [ ] Submit on **Blackboard**:
  1. Public Git repository link
  2. Project name (`GreenCity`) & full team members list
  3. Compiled Technical Document (PDF / Word)
  4. Session 4 Presentation slides
  5. Overall Architecture Diagram image (`global-architecture.png`)
