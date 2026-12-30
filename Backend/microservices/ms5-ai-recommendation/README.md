# MS5 — Shared AI & Intelligent Recommendation Service

- **Owners:** All 4 Team Members (Single designated presenter at Validation 1)
- **Stack:** Python 3.13 / FastAPI + MongoDB 7 (`greencity_ai_db`)
- **Port:** `8085`

## What it does
Ranks the three best employees for a complaint, with a reason for each. The administrator always decides.
- **Score:** specialty 40%, availability 20%, workload 20%, deadline 10%, overtime 10% (`app/scoring.py`).
- **Calls MS2** for employees. If MS2 is down it answers `503`: it never invents employees.
- **Calls MS3** for workloads. If MS3 is down it still ranks, with a warning.
- **Receives:** `TaskAssigned`, `TaskCompleted`, `TaskCancelled`, to store how each recommendation turned out.
- **History:** `GET /api/v1/recommendations` lists the city's last 50 with the choice and result; `GET /api/v1/models` gives how often the first suggestion was followed.

## Run Locally
```bash
pip install -r requirements.txt
uvicorn app.main:app --host 0.0.0.0 --port 8085 --reload
```
Endpoints:
- `GET http://localhost:8085/hello`
- `GET http://localhost:8085/docs` (Swagger UI)
