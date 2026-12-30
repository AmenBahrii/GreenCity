# GreenCity — Smart Municipal Environmental Operations Platform

**AWD Module — Distributed Web Architecture, 2026–2027**

GreenCity is a microservices-based smart-city platform connecting citizens, municipal administrators, human resources, field maintenance teams, and physical municipal resources—enhanced by a shared AI recommendation engine.

---

## 1. Team & Microservice Ownership


| Owner | Service ID | Domain | Tech Stack | Port | Database |
|---|---|---|---|---|---|
| | `ms1-citizen-complaint` | Citizen & Complaint Management | Java 17 / Spring Boot 3.3 | `8081` | **PostgreSQL 16** (`greencity_citizen_db`) |
| | `ms2-human-resources` | Human Resources Management | Java 17 / Spring Boot 3.3 | `8082` | **PostgreSQL 16** (`greencity_hr_db`) |
| | `ms3-field-operations` | Field Operations & Maintenance | Java 17 / Spring Boot 3.3 | `8083` | **PostgreSQL 16** (`greencity_operations_db`) |
| | `ms4-municipal-resources` | Municipal Resources & Environment | Java 17 / Spring Boot 3.3 | `8084` | **MySQL 8** (`greencity_resources_db`) |
| | `ms5-ai-recommendation` | Shared AI Recommendation Engine | Python 3.13 / FastAPI | `8085` | **MongoDB 7** (`greencity_ai_db`) |

### Shared Platform & Infrastructure

| Component | Port | Role |
|---|---|---|
| **Frontend (Angular)** | `4200` | Single-page web portal for Citizens, Administrators, and Field Employees |
| **API Gateway (`api-gateway`)** | `8080` | Single entry point, `lb://` Eureka routing, Keycloak OAuth2 JWT validation |
| **Eureka Server (`eureka-server`)** | `8761` | Dynamic service registration and discovery |
| **Config Server (`config-server`)** | `8888` | Centralized externalized configuration (`Backend/config-server/src/main/resources/configurations/`) |
| **Keycloak** | `8180` | Identity provider, OIDC/JWT auth & RBAC (`CITIZEN`, `ADMIN`, `EMPLOYEE`) |
| **RabbitMQ** | `5672` / `15672` | Asynchronous domain event broker (`greencity.events` topic exchange) |

---

## 2. Problem Statement & Scope

Municipal environmental management suffers from fragmented complaint reporting, manual staff scheduling that ignores live field workloads and leave, poor tracking of vehicle/equipment availability, and unverified cleanup outcomes.

**GreenCity** unifies the end-to-end lifecycle:
1. **Built and tested, with screens for the 3 roles:** Citizen complaint reporting & validation (`MS1`) → AI Top-3 Employee Recommendation (`MS5`) using HR skills/availability (`MS2`) and active tasks (`MS3`) → Field Task assignment, execution, before/after evidence & resource reservation (`MS3` + `MS4`) → Resolution tracking. Around it: attendance, leave and overtime (`MS2`); planned tasks and work records (`MS3`); bins, stock, maintenance and monthly indicators (`MS4`).
2. **Left for later (optional):** Automated image-based complaint classification and urgency prediction in `MS5`.

---

## 3. Database-per-Service Justification

GreenCity strictly enforces **Database per Service**: no cross-service SQL joins or JPA `@ManyToOne` foreign keys. Cross-service identifiers (`cityId`, `complaintId`, `employeeId`, `taskId`) are stored as plain scalar IDs and resolved via OpenFeign REST calls or RabbitMQ events.

- **MS1, MS2, MS3 → PostgreSQL 16:** Strong ACID consistency, rich constraint checking, and geospatial-ready indexing for coordinates, schedules, and task state histories.
- **MS4 → MySQL 8:** Reliable transactional row-locking for stock movements and conflict-free vehicle/equipment reservations.
- **MS5 → MongoDB 7:** Schema-flexible document storage for variable candidate score breakdowns, human-readable AI explanations, feedback payloads, and model version metadata.
- **Automated tests (`H2`):** Tests use an in-memory database and need neither Docker nor Eureka. Local runs use the Docker databases.

---

## 4. Inter-Service Communication & Resilience

- **Synchronous (`OpenFeign` + Eureka):** Used when the caller needs an immediate answer (`MS1 → MS5` top-3 recommendations, `MS5 → MS2` HR profiles/availability, `MS5 → MS3` active task counts, `MS3 → MS4` conflict-checked resource reservation, `MS4 → MS3` check that a task belongs to the employee taking stock).
- **Asynchronous (`RabbitMQ`):** Used for decoupled state notifications (`ComplaintValidated`, `TaskAssigned`, `TaskStarted`, `TaskCompleted`, `TaskCancelled`, `ResourceReserved`) with DLX/DLQ and idempotent consumers. Events are saved with the data first (outbox), so none is lost while RabbitMQ is down.
- **Failure Handling (Resilience4j Fallbacks):**
  - If `MS5` is down when validating a complaint, `MS1` completes validation and lets the admin assign manually via `MS2`/`MS3`.
  - If `MS4` is down during reservation, `MS3` keeps the employee assigned and puts the task in `PENDING_RESOURCES`; the admin retries from the task page.
  - If `MS2` is unreachable, `MS5` returns `503 Service Unavailable` rather than inventing employees, and `MS3` refuses assignments. If only `MS3` is unreachable, `MS5` still ranks, with a warning that workloads were not counted.
  - If `MS3` is unreachable when an employee takes stock, `MS4` refuses the movement (`503`) and the stock is unchanged.
  - If `RabbitMQ` is down, everything synchronous still works and events are sent when it is back.

---

## 5. Repository Structure

```text
GreenCity/
├── Backend/
│   ├── api-gateway/
│   ├── config-server/
│   ├── eureka-server/
│   ├── docker-compose.yml
│   └── microservices/
│       ├── pom.xml
│       ├── ms1-citizen-complaint/
│       ├── ms2-human-resources/
│       ├── ms3-field-operations/
│       ├── ms4-municipal-resources/
│       └── ms5-ai-recommendation/
├── Frontend/
├── Documentation/
│   ├── Diagrams/
│   ├── Presentation/
│   └── Technical-Document/
├── TODO.md
└── README.md
```

---

## 6. How to Run

### Prerequisites
- Java 17 or newer, Apache Maven 3.9+
- Python 3.11+ (for MS5)
- Node.js 20+ (for Frontend)
- Docker & Docker Compose (for full containerized stack)

### Run One Service (Coding)

Start the infrastructure first (see *Docker Compose* below). Each service then connects to its own database; Eureka is optional:

```bash
# Compile & test all Java services + gateway/eureka/config-server
cd Backend/microservices
mvn test

# Start MS1 (port 8081)
cd ms1-citizen-complaint
mvn spring-boot:run
# Test: http://localhost:8081/hello  |  Swagger: http://localhost:8081/swagger-ui.html
```

Start MS2 (`8082`), MS3 (`8083`), and MS4 (`8084`) the same way from their respective folders.

### Run MS5 (Python / FastAPI)

```bash
cd Backend/microservices/ms5-ai-recommendation
pip install -r requirements.txt
uvicorn app.main:app --host 0.0.0.0 --port 8085 --reload
# Test: http://localhost:8085/hello  |  Swagger: http://localhost:8085/docs
```

### Docker Compose

First time only: copy `Backend/.env.example` to `Backend/.env`, and change any port already used on your computer.

```bash
# Coding: databases, RabbitMQ and Keycloak only; run the services from your IDE
docker compose -f Backend/docker-compose.yml up -d

# Demo: everything
docker compose -f Backend/docker-compose.yml --profile full up -d --build

# Stop (data is kept)
docker compose -f Backend/docker-compose.yml --profile full down
```

### Log in

With the full stack running, open `http://localhost:4200`. Test accounts, roles, and how to get a token for Swagger or Postman: [Documentation/keycloak/README.md](Documentation/keycloak/README.md).

---

## 7. Documentation & Deliverables

- **Diagrams:** [Documentation/Diagrams/](Documentation/Diagrams/) (architecture, use cases, classes, sequence; each as `.svg` and `.png`)
- **Technical Document:** [Documentation/Technical-Document/](Documentation/Technical-Document/) (PDF made from the Markdown version; shorter LaTeX version)
- **Presentation:** [Documentation/Presentation/](Documentation/Presentation/) (slides and speaker guide)
- **Login, roles, test accounts:** [Documentation/keycloak/](Documentation/keycloak/)
- **Postman requests:** [Documentation/GreenCity.postman_collection.json](Documentation/GreenCity.postman_collection.json)
- **Project Checklist:** [TODO.md](TODO.md)
