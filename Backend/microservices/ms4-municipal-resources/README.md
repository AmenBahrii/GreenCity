# MS4 — Municipal Resources & Environment

- **Owner:** [Member 4 Name]
- **Port:** `8084`
- **Production Database:** MySQL 8 (greencity_resources_db) (`H2` in-memory for automated tests only)
- **Base API Prefixes:** `/api/v1/vehicles`, `/equipment`, `/reservations`, `/bins`, `/stock`, `/maintenance`, `/indicators`

## What it does
Holds vehicles, equipment, bins and stock, and reserves vehicles and equipment without double booking.
- **Receives:** `TaskCompleted` and `TaskCancelled`, which release the task's reservations. `TaskCompleted` also updates the month's indicators.
- **Calls MS3** when an employee takes stock, to check that the task is theirs. If MS3 is down, the movement is refused (`503`).
- **Sends:** `ResourceReserved`.
- **Reservations** are all or nothing: one item already taken refuses the whole request (`409`). Repeating the same request is safe.
- **Maintenance:** while it is in progress, the vehicle or equipment cannot be reserved.
- **Sample data:** created when the database is empty.

## Run Locally (start the Docker databases first)
```bash
mvn spring-boot:run
```
Test endpoints:
- `GET http://localhost:8084/hello`
- `GET http://localhost:8084/swagger-ui.html`
