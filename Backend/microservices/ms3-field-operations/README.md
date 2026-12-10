# MS3 — Field Operations & Maintenance

- **Owner:** [Member 3 Name]
- **Port:** `8083`
- **Production Database:** PostgreSQL 16 (greencity_operations_db) (`H2` in-memory used for standalone local/test validation)
- **Base API Prefix:** `/api/v1/tasks`

## Run Standalone
```bash
mvn spring-boot:run
```
Test endpoints:
- `GET http://localhost:8083/hello`
- `GET http://localhost:8083/swagger-ui.html`
