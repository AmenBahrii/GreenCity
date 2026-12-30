# MS1 — Citizen & Complaint Management

- **Owner:** [Member 1 Name]
- **Port:** `8081`
- **Production Database:** PostgreSQL 16 (greencity_citizen_db) (`H2` in-memory for automated tests only)
- **Base API Prefix:** `/api/v1/complaints`

## What it does
Citizens report problems with photos; the city's administrator validates or rejects them.
- **Calls:** MS5 for the top 3 employees when validating. If MS5 is down, validation still succeeds with `recommendationFallback: true`.
- **Sends:** `ComplaintValidated`.
- **Receives:** `TaskAssigned`, `TaskStarted`, `TaskCompleted`, which move the complaint to `ASSIGNED`, `IN_PROGRESS`, `RESOLVED`, and `TaskCancelled`, which closes it as `REJECTED` with the reason.
- **Files:** JPEG, PNG or PDF up to 5 MB, stored in `uploads/` (a Docker volume in the full stack).

## Run Locally (start the Docker databases first)
```bash
mvn spring-boot:run
```
Test endpoints:
- `GET http://localhost:8081/hello`
- `GET http://localhost:8081/swagger-ui.html`
