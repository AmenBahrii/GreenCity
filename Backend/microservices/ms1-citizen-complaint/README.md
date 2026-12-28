# MS1 — Citizen & Complaint Management

- **Owner:** [Member 1 Name]
- **Port:** `8081`
- **Production Database:** PostgreSQL 16 (greencity_citizen_db) (`H2` in-memory for automated tests only)
- **Base API Prefix:** `/api/v1/complaints`

## Run Locally (start the Docker databases first)
```bash
mvn spring-boot:run
```
Test endpoints:
- `GET http://localhost:8081/hello`
- `GET http://localhost:8081/swagger-ui.html`
