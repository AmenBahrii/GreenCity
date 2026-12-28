# MS2 — Human Resources Management

- **Owner:** [Member 2 Name]
- **Port:** `8082`
- **Production Database:** PostgreSQL 16 (greencity_hr_db) (`H2` in-memory for automated tests only)
- **Base API Prefix:** `/api/v1/employees`

## What it does
Holds employees, specialties and working hours, and answers who is available (used by MS5 and MS3).
- **Calls:** no other service, and uses no events.
- **Sign-in:** an employee's Keycloak account is linked to their record by verified email the first time they sign in.
- **Sample data:** created when the database is empty (4 employees in Tunis, 1 in Ariana).

## Run Locally (start the Docker databases first)
```bash
mvn spring-boot:run
```
Test endpoints:
- `GET http://localhost:8082/hello`
- `GET http://localhost:8082/swagger-ui.html`
