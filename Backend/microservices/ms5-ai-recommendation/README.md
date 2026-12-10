# MS5 — Shared AI & Intelligent Recommendation Service

- **Owners:** All 4 Team Members (Single designated presenter at Validation 1)
- **Stack:** Python 3.13 / FastAPI + MongoDB 7 (`greencity_ai_db`)
- **Port:** `8085`

## Run Locally
```bash
pip install -r requirements.txt
uvicorn app.main:app --host 0.0.0.0 --port 8085 --reload
```
Endpoints:
- `GET http://localhost:8085/hello`
- `GET http://localhost:8085/docs` (Swagger UI)
