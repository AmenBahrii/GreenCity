# MS2 — Human Resources Management

- **Owner:** [Member 2 Name]
- **Port:** `8082`
- **Production Database:** PostgreSQL 16 (greencity_hr_db) (`H2` in-memory for automated tests only)
- **Base API Prefixes:** `/api/v1/employees`, `/specialties`, `/leaves`, `/overtime`

## What it does
Holds employees, specialties and working hours, and answers who is available (used by MS5 and MS3).
- **Attendance:** employees check in and out; more than 10 minutes after the planned start is `LATE`.
- **Overtime:** found at check-out, from 15 minutes over the planned hours. The administrator approves it (it then counts in MS5's ranking) or refuses it (it is deleted).
- **Leave:** the employee asks, the administrator decides. Approved leave makes the employee unavailable on those days.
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
