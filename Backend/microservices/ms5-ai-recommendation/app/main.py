import os
from contextlib import asynccontextmanager
import py_eureka_client.eureka_client as eureka_client
from fastapi import FastAPI
from app.models import CandidateScoreDTO, RecommendationRequestDTO, RecommendationResponseDTO
from app.security import Admin, require_own_city


@asynccontextmanager
async def lifespan(app: FastAPI):
    await eureka_client.init_async(
        eureka_server=os.getenv("EUREKA_SERVER_URL", "http://localhost:8761/eureka/"),
        app_name="ms5-ai-recommendation",
        instance_port=int(os.getenv("SERVER_PORT", "8085")),
        # Set explicitly: auto-detection can pick a disconnected network adapter
        instance_host=os.getenv("INSTANCE_HOST", "localhost"),
    )
    try:
        yield
    finally:
        await eureka_client.stop_async()


app = FastAPI(
    title="MS5 — Shared AI & Intelligent Recommendation Service",
    description="GreenCity shared AI recommendation microservice (MongoDB 7 + FastAPI)",
    version="1.0.0",
    lifespan=lifespan,
)


@app.get("/hello")
def hello():
    return {
        "service": "ms5-ai-recommendation",
        "status": "UP",
        "message": "Hello World from MS5 Shared AI Recommendation Service!",
    }


@app.get("/health")
def health():
    return {"status": "UP", "database": "mongodb"}


@app.post("/api/v1/recommendations/employees", response_model=RecommendationResponseDTO)
def recommend_employees(payload: RecommendationRequestDTO, admin: Admin):
    require_own_city(admin, payload.city_id)
    # Validation 1 placeholder response matching planned API contract
    return RecommendationResponseDTO(
        complaintId=payload.complaint_id,
        algorithmVersion="v1.0-weighted-scoring",
        candidates=[
            CandidateScoreDTO(
                employeeId=101,
                rank=1,
                totalScore=94.0,
                specialtyScore=98.0,
                availabilityScore=95.0,
                workloadScore=92.0,
                overtimeScore=90.0,
                deadlineScore=95.0,
                explanation="Best specialty match, available, low active workload.",
            )
        ],
    )
