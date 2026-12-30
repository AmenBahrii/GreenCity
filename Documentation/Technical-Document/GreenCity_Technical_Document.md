# GreenCity — Technical Architecture & Modeling Document

**Module:** Distributed Web Architecture (AWD) — Validation 1  
**Academic Year:** 2026–2027  
**Project Name:** GreenCity — Smart Municipal Environmental Operations Platform  
**Repository:** `https://github.com/AmenBahrii/GreenCity`  

---

## 1. Team & Work Distribution

| Member | Microservice / Component | Responsibility | Stack | Port | Database |
|---|---|---|---|---|---|
| **[Member 1 Name]** | `ms1-citizen-complaint` (MS1) | Cities, citizens, complaints, attachments, validation & tracking | Java 21 / Spring Boot 3.3 | `8081` | PostgreSQL 16 (`greencity_citizen_db`) |
| **[Member 2 Name]** | `ms2-human-resources` (MS2) | Employees, specialties, schedules, attendance, leave, overtime | Java 21 / Spring Boot 3.3 | `8082` | PostgreSQL 16 (`greencity_hr_db`) |
| **[Member 3 Name]** | `ms3-field-operations` (MS3) | Tasks, multi-employee assignments, evidence, status history, operations | Java 21 / Spring Boot 3.3 | `8083` | PostgreSQL 16 (`greencity_operations_db`) |
| **[Member 4 Name]** | `ms4-municipal-resources` (MS4) | Vehicles, bins, equipment, stock, reservations, maintenance, indicators | Java 21 / Spring Boot 3.3 | `8084` | MySQL 8 (`greencity_resources_db`) |
| **All 4 Members** *(Presenter: [Designated Member])* | `ms5-ai-recommendation` (MS5) | AI Top-3 employee ranking, scoring explanations, feedback & model versions | Python 3.13 / FastAPI | `8085` | MongoDB 7 (`greencity_ai_db`) |
| **All 4 Members** | Shared Infrastructure & Frontend | API Gateway, Eureka, Config Server, Keycloak, RabbitMQ, Docker, Angular Frontend | Spring Cloud / Angular | `4200`, `8080`, `8761`, `8888`, `8180` | — |

---

## 2. Project Overview, Problem Statement & Functional Analysis

### 2.1 Problem Statement
Municipal environmental departments deal with disconnected workflows when handling citizen environmental issues (damaged trees, overflowing bins, illegal dumping, road degradation):
1. **Fragmented reporting:** Citizens lack a unified channel with geolocation, photo evidence, and live tracking.
2. **Manual, unoptimized dispatching:** Supervisors assign field workers without visibility into certifications, leave requests, overtime fatigue, or current task workload.
3. **Resource conflicts:** Vehicles, equipment, and stock consumables are tracked separately, leading to double-booking and delayed interventions.
4. **Lack of accountability:** Completed field interventions rarely enforce before/after photo proof or feed operational environmental metrics.

### 2.2 Actors & Main Use Cases

| Actor | Role Description | Core Use Cases |
|---|---|---|
| **Citizen** | Authenticated resident (`CITIZEN`) | Register profile, submit environmental complaints with location/photos, track complaint status history and resolution. |
| **Municipal Administrator** | Supervisor / dispatcher (`ADMIN`) | Validate or reject complaints, confirm priority, review AI Top-3 employee recommendations, assign tasks, verify completion evidence, manage HR/resources. |
| **Field Employee** | Municipal technician / crew (`EMPLOYEE`) | Check work schedule, check in/out, submit leave requests, inspect assigned tasks, reserve equipment/vehicles, upload before/after evidence, log `OperationRecord`. |
| **AI Recommendation Engine (MS5)** | Automated internal system actor | Rank eligible employees from MS2/MS3 features, explain scores, capture admin override feedback and task outcomes. |

### 2.3 Realistic Scope: Core MVP vs. Phase 2 Extensions
To keep the implementation realistic within the semester timeline:
- **Core MVP Scope (Mandatory Delivery):** Full CRUD and workflow integration across MS1–MS4 (`City`, `CitizenProfile`, `Complaint`, `Employee`, `Specialty`, `WorkSchedule`, `Attendance`, `LeaveRequest`, `Task`, `TaskAssignment`, `TaskEvidence`, `OperationRecord`, `Vehicle`, `Bin`, `Equipment`, `StockItem`, `ResourceReservation`, `EnvironmentalIndicator`), **MS5 Employee Recommendation Engine (Top 3 scoring + explanations)**, Keycloak RBAC, API Gateway, Eureka, Config Server, RabbitMQ, Docker Compose, and Angular Frontend.
- **Phase 2 / Optional Extensions:** Automated complaint image classification (`MS5`), ML priority prediction (`MS5`), and advanced predictive maintenance analytics.

---

## 3. Microservice Breakdown & Bounded Contexts

GreenCity enforces **one microservice per business capability (bounded context)** rather than per table or per screen:

1. **MS1 — Citizen & Complaint Management (`ms1-citizen-complaint`):** Owns municipality definitions (`City`), citizen profiles, environmental complaints, attachments, and complaint status audit logs.
2. **MS2 — Human Resources Management (`ms2-human-resources`):** Owns municipal employees, specialties, certifications, weekly work schedules, attendance/check-ins, leave requests, and overtime. Does *not* own task assignments.
3. **MS3 — Field Operations & Maintenance (`ms3-field-operations`):** Owns tasks, employee assignments, execution status transitions, before/after evidence, and polymorphic `OperationRecord` logs. *MS3 owns assignments; MS2 owns employees; MS5 only recommends.*
4. **MS4 — Municipal Resources & Environmental Monitoring (`ms4-municipal-resources`):** Owns physical fleet (`Vehicle`), smart/monitored `Bin`s, `Equipment`, `StockItem`/`StockMovement`, conflict-checked `ResourceReservation`, `ResourceMaintenance`, and `EnvironmentalIndicator` records.
5. **MS5 — Shared AI & Intelligent Recommendation (`ms5-ai-recommendation`):** Stateless intelligence service + recommendation log store. Never owns core business tables; consumes HR and task data via APIs to rank candidates and explain decisions.

---

## 4. Database Ownership & Polyglot Persistence Justification

### 4.1 Strict Isolation Rule
Each microservice owns its private database schema. **Cross-service `@ManyToOne` annotations and SQL foreign keys are strictly forbidden.** Foreign identifiers are persisted as scalar values and resolved via APIs or events:

| Owner Service | External Field Stored | Source Service | Resolution Mechanism |
|---|---|---|---|
| **MS2, MS3, MS4, MS5** | `cityId` | **MS1** (`City`) | Sync OpenFeign/REST (`GET /api/v1/cities/{id}`) |
| **MS3** | `complaintId` | **MS1** (`Complaint`) | Async `ComplaintValidated` event + Sync OpenFeign (`GET /api/v1/complaints/{id}`) |
| **MS3, MS5** | `employeeId` | **MS2** (`Employee`) | Sync OpenFeign/REST (`GET /api/v1/employees/{id}`, `/availability`) |
| **MS4** | `taskId` | **MS3** (`Task`) | Sync OpenFeign (`GET /api/v1/tasks/{id}`) + Async `TaskCompleted` event |
| **MS5** | `complaintId` | **MS1** (`Complaint`) | Sync REST (`POST /api/v1/recommendations/employees` payload / MS1 API) |
| **MS5** | `taskOutcome` / workload | **MS3** (`Task`) | Sync REST (`GET /api/v1/tasks/workload`) + Async `TaskCompleted` event |

### 4.2 Database Engine Choices & Justifications

| Service | Production / Docker DB | Local Dev / Test DB | Justification |
|---|---|---|---|
| **MS1** | **PostgreSQL 16** (`greencity_citizen_db`) | H2 (in-memory) | Strong relational integrity across `City` → `Complaint` → `ComplaintStatusHistory`, enum/timestamp indexing, and geospatial coordinate readiness (`latitude`, `longitude`). |
| **MS2** | **PostgreSQL 16** (`greencity_hr_db`) | H2 (in-memory) | Strict relational constraints for multi-table HR joins (`Employee`, `WorkSchedule`, `Attendance`, `LeaveRequest`, `OvertimeRecord`). |
| **MS3** | **PostgreSQL 16** (`greencity_operations_db`) | H2 (in-memory) | ACID transactions protecting task state transitions, multi-employee assignments, and audit histories. |
| **MS4** | **MySQL 8** (`greencity_resources_db`) | H2 (in-memory) | Mature InnoDB row-level transactional locking to guarantee conflict-free `ResourceReservation` windows and consistent `StockItem` deductions. |
| **MS5** | **MongoDB 7** (`greencity_ai_db`) | SQLite / Mock | Document-oriented storage fits nested candidate score vectors, variable human-readable AI explanations, model metadata, and feedback logs without rigid DDL migrations. |

---

## 5. Technical Architecture & Technology Stack

### 5.1 Required Stack Mapping
- **Frontend (`:4200`):** **Angular 19+** Single-Page Application using `keycloak-js` (OIDC Authorization Code + PKCE). Sends all API requests exclusively through the API Gateway with `Authorization: Bearer <JWT>`.
- **Keycloak (`:8180`):** Central identity provider (`greencity` realm) managing roles `CITIZEN`, `ADMIN`, and `EMPLOYEE`. Citizens register themselves; each administrator carries a `city_id` claim and manages only that city. The JWT `sub` claim acts as `keycloakUserId` across MS1/MS2 and `validatedBy` / `assignedBy` / `changedBy` audit fields.
- **API Gateway (`:8080`):** Spring Cloud Gateway validating JWT signatures via Keycloak JWK Set, enforcing coarse route/role security (`401`/`403`), and routing via `lb://SERVICE-NAME` using Eureka.
- **Eureka Server (`:8761`):** Service registry where MS1–MS4 (via `spring-cloud-starter-netflix-eureka-client`) and MS5 (via Eureka REST registration or `py_eureka_client`) register for dynamic discovery.
- **Spring Cloud Config Server (`:8888`):** Serves centralized YAML/properties from `Backend/config-server/src/main/resources/configurations/` to MS1–MS4 at startup (Docker profile).
- **RabbitMQ (`:5672` / `:15672`):** Topic exchange `greencity.events` with per-consumer durable queues, Dead Letter Exchange/Queue (`DLX`/`DLQ`), and `eventId` idempotency keys.
- **Docker & Docker Compose:** Containerizes every microservice, infrastructure server, and database on an isolated bridge network (`greencity-net`).

---

## 6. Microservice Designs & REST API Contracts

### 6.1 MS1 — Citizen & Complaint Management (`:8081`, `/api/v1`)
**Enums:**  
- `ProblemCategory`: `ILLEGAL_DUMPING, OVERFLOWING_BIN, DAMAGED_TREE, ROAD_DAMAGE, STREET_CLEANING, WATER_LEAK, OTHER`  
- `Priority`: `LOW, MEDIUM, HIGH, CRITICAL`  
- `ComplaintStatus`: `SUBMITTED, UNDER_REVIEW, VALIDATED, REJECTED, ASSIGNED, IN_PROGRESS, RESOLVED`

| Method | URI | Purpose | Status Codes |
|---|---|---|---|
| `POST` | `/api/v1/complaints` | Citizen submits complaint | `201 Created`, `400 Bad Request`, `401 Unauthorized` |
| `GET` | `/api/v1/complaints` | List/filter complaints (`cityId`, `status`) | `200 OK`, `401 Unauthorized` |
| `GET` | `/api/v1/complaints/{id}` | Get complaint details & history | `200 OK`, `404 Not Found` |
| `PUT` / `DELETE` | `/api/v1/complaints/{id}` | Citizen edits or deletes a complaint nobody has looked at yet | `200 OK`, `204 No Content`, `400`, `403`, `404`, `409` |
| `PUT` | `/api/v1/complaints/{id}/review` | Admin starts the review (optional) | `200 OK`, `403`, `404`, `409` |
| `PUT` | `/api/v1/complaints/{id}/validate` | Admin validates & triggers MS5 recommendation | `200 OK`, `400`, `403 Forbidden`, `404`, `409 Conflict` |
| `PUT` | `/api/v1/complaints/{id}/reject` | Admin rejects complaint with reason | `200 OK`, `400`, `403 Forbidden`, `404`, `409 Conflict` |
| `POST` | `/api/v1/complaints/{id}/attachments` | Upload a photo or PDF (multipart, 5 MB at most) | `201 Created`, `400`, `404 Not Found`, `413 Payload Too Large` |
| `GET` | `/api/v1/complaints/{id}/attachments/files/{name}` | Read an uploaded file | `200 OK`, `403`, `404` |
| `GET`/`POST` | `/api/v1/cities` | List or register municipality | `200 OK`, `201 Created`, `403`, `409` |


### 6.2 MS2 — Human Resources Management (`:8082`, `/api/v1`)
**Enums:** `EmploymentStatus` (`ACTIVE, ON_LEAVE, SUSPENDED, TERMINATED`), `AttendanceStatus` (`PRESENT, LATE, ABSENT, ON_LEAVE`), `LeaveStatus` (`PENDING, APPROVED, REJECTED, CANCELLED`)

| Method | URI | Purpose | Status Codes |
|---|---|---|---|
| `POST` | `/api/v1/employees` | Register municipal employee | `201 Created`, `400`, `403`, `409 Conflict` |
| `GET` | `/api/v1/employees` & `/api/v1/employees/{id}` | List the city's employees / read one with specialties | `200 OK`, `404 Not Found` |
| `GET` | `/api/v1/employees/me` | The signed-in employee's own record, linked by verified email at first sign-in | `200 OK`, `404` |
| `PATCH` | `/api/v1/employees/{id}/status` | Change the employment status | `200 OK`, `400`, `403`, `404` |
| `GET`/`POST` | `/api/v1/specialties` | List or add specialties | `200 OK`, `201 Created`, `409` |
| `GET` | `/api/v1/employees/availability` | Compute available employees (`cityId`, `specialty`, `date`) | `200 OK`, `400 Bad Request` |
| `POST` | `/api/v1/employees/{id}/specialties` | Link specialty & certification | `201 Created`, `400`, `404`, `409` |
| `POST` | `/api/v1/employees/{id}/schedules` | Define `WorkSchedule` entries | `201 Created`, `400`, `404` |
| `GET` | `/api/v1/employees/attendance` & `/api/v1/employees/{id}/attendance` | The city's attendance for a day / one employee's | `200 OK`, `403`, `404` |
| `POST` | `/api/v1/employees/{id}/attendance/check-in` & `/check-out` | The employee arrives or leaves. Late arrivals and overtime are worked out from the schedule | `200 OK`, `403`, `404`, `409` |
| `GET`/`POST` | `/api/v1/leaves` | List or ask for leave | `200 OK`, `201 Created`, `400`, `403`, `409` |
| `PUT` | `/api/v1/leaves/{id}/decision` & `/cancel` | Admin approves or rejects / employee cancels | `200 OK`, `400`, `403`, `404`, `409` |
| `GET`/`PUT` | `/api/v1/overtime` & `/api/v1/overtime/{id}/decision` | List overtime / approve or refuse it | `200 OK`, `400`, `403`, `404`, `409` |

### 6.3 MS3 — Field Operations & Maintenance (`:8083`, `/api/v1`)
**Enums:** `OperationType` (`TREE_CARE, WASTE_COLLECTION, BIN_MAINTENANCE, ROAD_REPAIR, STREET_CLEANING, GENERAL_MAINTENANCE`), `TaskStatus` (`PENDING_ASSIGNMENT, ASSIGNED, PENDING_RESOURCES, IN_PROGRESS, PENDING_VERIFICATION, COMPLETED, CANCELLED`), `AssignmentStatus` (`ASSIGNED, ACCEPTED, COMPLETED, REASSIGNED`), `EvidenceType` (`BEFORE_PHOTO, AFTER_PHOTO, DOCUMENT`)

| Method | URI | Purpose | Status Codes |
|---|---|---|---|
| `POST` | `/api/v1/tasks` | Create operational task (or auto-created via event) | `201 Created`, `400`, `403` |
| `GET` | `/api/v1/tasks` & `/api/v1/tasks/{id}` | List tasks (`complaintId`, `status`) / read one with assignment, evidence and history | `200 OK`, `403`, `404 Not Found` |
| `GET` | `/api/v1/tasks/workload` | Active tasks & deadlines per employee (for MS5) | `200 OK`, `400` |
| `POST` | `/api/v1/tasks/{id}/assign` | Assign an employee, verify MS2, reserve MS4 resources | `200 OK`, `400`, `403`, `404`, `409 Conflict`, `503 Service Unavailable` |
| `PUT` | `/api/v1/tasks/{id}/resources` | Retry or change the reservation of a task in `PENDING_RESOURCES` | `200 OK`, `400`, `403`, `404`, `409`, `503` |
| `PATCH` | `/api/v1/tasks/{id}/status` | Employee updates task lifecycle status | `200 OK`, `400`, `403`, `404`, `409` |
| `POST` | `/api/v1/tasks/{id}/evidence` | Upload a before/after photo or PDF (multipart, 5 MB at most) | `201 Created`, `400`, `404`, `413` |
| `GET` | `/api/v1/tasks/{id}/files/{name}` | Read an evidence file | `200 OK`, `403`, `404` |
| `POST` | `/api/v1/tasks/{id}/operations` | Log `OperationRecord` (quantity, unit, materials) | `201 Created`, `400`, `404` |
| `PUT` | `/api/v1/tasks/{id}/unassign` | Admin takes the task back to give it to somebody else, with a reason | `200 OK`, `400`, `403`, `404`, `409` |
| `PUT` | `/api/v1/tasks/{id}/cancel` | Admin cancels with a reason & emits `TaskCancelled` | `200 OK`, `400`, `403`, `404`, `409` |
| `PUT` | `/api/v1/tasks/{id}/verify` | Admin verifies work & emits `TaskCompleted` | `200 OK`, `403`, `404`, `409` |

### 6.4 MS4 — Municipal Resources & Environmental Monitoring (`:8084`, `/api/v1`)
**Enums:** `VehicleType`, `ResourceStatus`, `BinCondition`, `MovementType`, `ResourceType`, `ReservationStatus`, `MaintenanceStatus`

| Method | URI | Purpose | Status Codes |
|---|---|---|---|
| `GET`/`POST` | `/api/v1/vehicles` & `PATCH /api/v1/vehicles/{id}/status` | Manage fleet vehicles & availability | `200 OK`, `201 Created`, `400`, `404` |
| `GET`/`POST` | `/api/v1/bins` & `PATCH /api/v1/bins/{id}/telemetry` | Track municipal bins & fill levels | `200 OK`, `201 Created`, `400`, `404` |
| `GET`/`POST` | `/api/v1/equipment` & `PATCH /api/v1/equipment/{id}/status` | Manage tools | `200 OK`, `201 Created`, `400`, `404` |
| `GET`/`POST` | `/api/v1/stock` | List stock (low items marked) or add an item | `200 OK`, `201 Created`, `400`, `403` |
| `GET`/`POST` | `/api/v1/stock/{id}/movements` | List movements / record IN or OUT. An employee takes stock only for their own task in progress | `200 OK`, `201 Created`, `400`, `403`, `404`, `409 Conflict`, `503 Service Unavailable` |
| `POST` | `/api/v1/reservations` | Reserve vehicle/equipment with overlap check | `201 Created`, `400`, `404`, `409 Conflict` |
| `DELETE` | `/api/v1/reservations/{id}` | Release/cancel reservation | `204 No Content`, `404 Not Found` |
| `GET`/`POST` | `/api/v1/maintenance` & `PATCH /api/v1/maintenance/{id}` | Plan, start, complete or cancel maintenance | `200 OK`, `201 Created`, `400`, `403`, `404`, `409` |
| `GET` | `/api/v1/indicators` | The city's monthly indicators, counted from finished tasks and bins | `200 OK`, `403` |

### 6.5 MS5 — Shared AI & Intelligent Recommendation (`:8085`, `/api/v1`)
**MongoDB Collections:** `recommendation_requests`, `recommendations`, `recommendation_feedback`, `model_versions`

| Method | URI | Purpose | Status Codes |
|---|---|---|---|
| `GET` | `/hello` & `/health` | Service liveness & dependency status | `200 OK` |
| `POST` | `/api/v1/recommendations/employees` | Compute Top-3 employee ranking + explanations | `200 OK`, `422 Unprocessable Entity`, `503 Service Unavailable` |
| `GET` | `/api/v1/recommendations` | The city's last 50 recommendations, with choice and result | `200 OK`, `403` |
| `GET` | `/api/v1/recommendations/{complaint_id}` | Fetch saved recommendation & scores | `200 OK`, `404 Not Found` |
| `POST` | `/api/v1/recommendations/{id}/feedback` | Record admin selection / override reason | `201 Created`, `400`, `404` |
| `GET` | `/api/v1/models` | The scoring version, and how often the city followed its first suggestion | `200 OK` |

---

## 7. Inter-Service Communication, Events & Unavailability Fallbacks

### 7.1 Synchronous (`OpenFeign`) vs. Asynchronous (`RabbitMQ`) Justifications

| Caller → Callee | Mode & Tech | Payload / Event | Justification | Unavailability / Failure Behavior |
|---|---|---|---|---|
| **MS1 → MS5** | **Sync** (`OpenFeign`) | `RecommendationRequestDTO` → Top 3 candidates | Admin needs immediate suggestions while reviewing a complaint in the UI. | **Resilience4j Fallback:** Validation still succeeds; returns `recommendationFallback: true` so admin can select employees manually via MS2/MS3. |
| **MS5 → MS2** | **Sync** (`HTTP/REST` via Eureka) | `GET /employees/availability` | Live schedules, leave, and overtime must be current at ranking time. | Returns `503 Service Unavailable`; never invents employee data. |
| **MS5 → MS3** | **Sync** (`HTTP/REST` via Eureka) | `GET /tasks/workload` | Active assignments and deadlines must be fresh to avoid overloading workers. | The ranking is still returned, with a `warning` and "workload unknown" in each explanation. |
| **MS3 → MS2** | **Sync** (`OpenFeign`) | `GET /employees/{id}` | Must confirm employee exists and is `ACTIVE` before creating `TaskAssignment`. | Assignment refused with `503 Service Unavailable`; the task is unchanged. |
| **MS3 → MS4** | **Sync** (`OpenFeign`) | `POST /reservations` | Must guarantee immediate conflict detection (`201` vs. `409`) so two tasks do not book the same truck. | **Fallback:** the employee stays assigned and the task waits in `PENDING_RESOURCES`. The administrator retries from the task page (`PUT /tasks/{id}/resources`). |
| **MS4 → MS3** | **Sync** (`OpenFeign`) | `GET /tasks/{id}` | An employee may take stock only for their own task in progress. | The movement is refused with `503`; the stock is unchanged. |
| **MS1 → MS3** | **Async** (`RabbitMQ`) | `ComplaintValidated` | MS1 should not block waiting for task persistence in MS3. | Persisted in RabbitMQ durable queue + DLX/DLQ; MS3 consumer is idempotent on `complaintId`. |
| **MS3 → MS1, MS4, MS5** | **Async** (`RabbitMQ`) | `TaskAssigned`, `TaskStarted`, `TaskCompleted`, `TaskCancelled` | Services react independently: MS1 moves the complaint to `ASSIGNED`, `IN_PROGRESS`, `RESOLVED`, or `REJECTED` when the work is cancelled; MS4 releases reservations when the task ends and updates the indicators; MS5 stores the outcome. | Durable queues + `eventId` deduplication + DLQ for manual replay. |
| **MS4 → MS3** | **Async** (`RabbitMQ`) | `ResourceReserved` | Confirms a reservation; also unblocks a task when the answer of the synchronous call was lost. | Idempotent consumer updates the MS3 task. |

**Outbox:** MS1, MS3 and MS4 save each event in an `outbox_events` table in the same transaction as the change itself. A sender publishes it every 500 ms and marks it sent once RabbitMQ confirms. If RabbitMQ is down, no event is lost: it leaves when RabbitMQ is back.

---

## 8. Git Organization, Project Management, Schedule & Risks

### 8.1 Git Workflow & Project Management
- **Repository:** Public GitHub repository structured with `Backend/`, `Frontend/`, `Documentation/`, and `README.md`, with the instructor added as a collaborator.
- **Branching & Ownership:** Each student develops on feature branches (`feat/ms1-...`, `feat/ms2-...`, `feat/ms3-...`, `feat/ms4-...`, `feat/ms5-...`) and commits directly under their own GitHub account.
- **Project Tracking:** GitHub Projects Kanban board (`Backlog`, `Design Validated`, `In Progress`, `Integration Test`, `Done`) with each issue labeled by microservice and owner.

### 8.2 Provisional Schedule
1. **Sessions 1–4 (Completed / Current):** Topic selection, domain modeling, API & event contracts, diagrams, skeleton projects, Validation 1 defense.
2. **Sessions 5–7:** Implement CRUD, PostgreSQL/MySQL/MongoDB repositories, unit tests, and Keycloak RBAC per microservice; implement MS5 scoring engine.
3. **Sessions 8–9:** Connect OpenFeign clients + Resilience4j fallbacks + RabbitMQ event flows; wire Angular Frontend via API Gateway; full Docker Compose integration testing.
4. **Session 10:** Final end-to-end defense and demonstration.

### 8.3 Main Risks & Mitigations

| Risk | Impact | Mitigation |
|---|---|---|
| **Cross-service integration delays** | High | Lock REST DTOs and RabbitMQ schemas early; test with OpenAPI/Swagger + Postman collection. |
| **Service unavailability cascading** | High | Wrap OpenFeign clients with Resilience4j timeouts & explicit fallback paths (MS1→MS5, MS3→MS4). |
| **Duplicate RabbitMQ events** | Medium | Enforce unique `eventId` idempotency keys and configure Dead Letter Queues (`DLX`/`DLQ`). |
| **Keycloak JWT mismatch across services** | Medium | Verify the JWT at the API Gateway and again in every service, with one issuer and a shared realm export (`greencity-realm.json`). |
| **MS5 Python service discovery mismatch** | Medium | Register MS5 explicitly with Eureka via `py_eureka_client` / REST heartbeat and configure Gateway fallback route in Docker. |
