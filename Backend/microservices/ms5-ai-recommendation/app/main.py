from fastapi import FastAPI
from app.models import CandidateScoreDTO, RecommendationRequestDTO, RecommendationResponseDTO

app = FastAPI(
    title="MS5 — Shared AI & Intelligent Recommendation Service",
    description="GreenCity shared AI recommendation microservice (MongoDB 7 + FastAPI)",
    version="1.0.0",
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
def recommend_employees(payload: RecommendationRequestDTO):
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
