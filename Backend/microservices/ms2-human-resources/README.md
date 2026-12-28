# MS2 — Human Resources Management

- **Owner:** [Member 2 Name]
- **Port:** `8082`
- **Production Database:** PostgreSQL 16 (greencity_hr_db) (`H2` in-memory for automated tests only)
- **Base API Prefix:** `/api/v1/employees`

## Run Locally (start the Docker databases first)
```bash
mvn spring-boot:run
```
Test endpoints:
- `GET http://localhost:8082/hello`
- `GET http://localhost:8082/swagger-ui.html`
