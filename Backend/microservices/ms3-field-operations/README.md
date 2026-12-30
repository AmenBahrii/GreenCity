# MS3 — Field Operations & Maintenance

- **Owner:** [Member 3 Name]
- **Port:** `8083`
- **Production Database:** PostgreSQL 16 (greencity_operations_db) (`H2` in-memory for automated tests only)
- **Base API Prefix:** `/api/v1/tasks`

## What it does
Turns validated complaints into tasks: assign, reserve, start, prove, verify.
- **Planned tasks:** the administrator can also create a task without a complaint, such as emptying a full bin.
- **Work done:** the employee records quantities and materials (`OperationRecord`).
- **Change of plan:** a task can be given to somebody else (`unassign`) or cancelled, with a reason.
- **Receives:** `ComplaintValidated` (creates the task), `ResourceReserved`.
- **Sends:** `TaskAssigned`, `TaskStarted`, `TaskCompleted`, `TaskCancelled`.
- **Calls MS2** to check the employee. If MS2 is down, the assignment is refused (`503`).
- **Calls MS4** to reserve. If MS4 is down, the employee stays assigned and the task waits in `PENDING_RESOURCES` until the administrator retries.

## Run Locally (start the Docker databases first)
```bash
mvn spring-boot:run
```
Test endpoints:
- `GET http://localhost:8083/hello`
- `GET http://localhost:8083/swagger-ui.html`
