# MS4 — Municipal Resources & Environment

- **Owner:** [Member 4 Name]
- **Port:** `8084`
- **Production Database:** MySQL 8 (greencity_resources_db) (`H2` in-memory for automated tests only)
- **Base API Prefix:** `/api/v1/vehicles`

## Run Locally (start the Docker databases first)
```bash
mvn spring-boot:run
```
Test endpoints:
- `GET http://localhost:8084/hello`
- `GET http://localhost:8084/swagger-ui.html`
