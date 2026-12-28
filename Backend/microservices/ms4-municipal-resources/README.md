# MS4 — Municipal Resources & Environment

- **Owner:** [Member 4 Name]
- **Port:** `8084`
- **Production Database:** MySQL 8 (greencity_resources_db) (`H2` in-memory for automated tests only)
- **Base API Prefix:** `/api/v1/vehicles`

## What it does
Holds vehicles and equipment, and reserves them without double booking.
- **Receives:** `TaskCompleted`, which releases the task's reservations.
- **Sends:** `ResourceReserved`.
- **Reservations** are all or nothing: one item already taken refuses the whole request (`409`). Repeating the same request is safe.
- **Sample data:** created when the database is empty.

## Run Locally (start the Docker databases first)
```bash
mvn spring-boot:run
```
Test endpoints:
- `GET http://localhost:8084/hello`
- `GET http://localhost:8084/swagger-ui.html`
