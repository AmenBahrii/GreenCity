# MS1 — Citizen & Complaint Management

- **Owner:** [Member 1 Name]
- **Port:** `8081`
- **Production Database:** PostgreSQL 16 (greencity_citizen_db) (`H2` in-memory used for standalone local/test validation)
- **Base API Prefix:** `/api/v1/complaints`

## Run Standalone
```bash
mvn spring-boot:run
```
Test endpoints:
- `GET http://localhost:8081/hello`
- `GET http://localhost:8081/swagger-ui.html`
