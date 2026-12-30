import asyncio
import os
from contextlib import asynccontextmanager
from datetime import date, timezone
from typing import Annotated

import py_eureka_client.eureka_client as eureka_client
from fastapi import Depends, FastAPI, HTTPException, Request, status
from fastapi.responses import JSONResponse
from pymongo.errors import PyMongoError

from app import clients, events, scoring
from app.models import (FeedbackRequestDTO, FeedbackResponseDTO, ModelVersionDTO, RecommendationHistoryDTO,
                        RecommendationRequestDTO, RecommendationResponseDTO)
from app.security import Admin, Token, own_city, require_own_city
from app.store import Store


@asynccontextmanager
async def lifespan(app: FastAPI):
    await eureka_client.init_async(
        eureka_server=os.getenv("EUREKA_SERVER_URL", "http://localhost:8761/eureka/"),
        app_name="ms5-ai-recommendation",
        instance_port=int(os.getenv("SERVER_PORT", "8085")),
        # Set explicitly: auto-detection can pick a disconnected network adapter
        instance_host=os.getenv("INSTANCE_HOST", "localhost"),
        # Also how often the list of services is refreshed; 30 by default
        renewal_interval_in_secs=5,
    )
    listener = asyncio.create_task(events.listen(get_store()))
    try:
        yield
    finally:
        listener.cancel()
        await eureka_client.stop_async()


app = FastAPI(
    title="MS5 — Shared AI & Intelligent Recommendation Service",
    description="GreenCity shared AI recommendation microservice (MongoDB 7 + FastAPI)",
    version="1.0.0",
    lifespan=lifespan,
)

_store: Store | None = None


def get_store() -> Store:
    global _store
    _store = _store or Store()
    return _store


Db = Annotated[Store, Depends(get_store)]


@app.exception_handler(PyMongoError)
async def mongo_down(request: Request, error: PyMongoError):
    return JSONResponse({"detail": "MongoDB is not answering"}, status.HTTP_503_SERVICE_UNAVAILABLE)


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
async def recommend_employees(payload: RecommendationRequestDTO, admin: Admin, token: Token, store: Db):
    """The three best employees for a complaint. 503 if MS2 is down; without MS3 the workload counts as 0."""
    require_own_city(admin, payload.city_id)
    request_id = await store.save_request(payload.model_dump(by_alias=True))
    today = date.today()
    employees, workload = await asyncio.gather(
        clients.available_employees(payload.city_id, today.isoformat(), token),
        clients.workload(token),
        return_exceptions=True,
    )
    if isinstance(employees, BaseException):
        await store.close_request(request_id, "FAILED")
        raise HTTPException(status.HTTP_503_SERVICE_UNAVAILABLE,
                            "Human resources (MS2) is not answering, so nobody can be recommended") from employees

    workload_down = isinstance(workload, BaseException)
    warning = None
    if not employees:
        warning = "No employee of this city is free in the next seven days"
    elif workload_down:
        warning = "Field operations (MS3) did not answer: current workloads were not counted"
    candidates = scoring.rank(employees, {} if workload_down else workload, payload.problem_category,
                              payload.priority, today, workload_known=not workload_down)
    recommendation = {
        "requestId": request_id, "complaintId": payload.complaint_id, "cityId": payload.city_id,
        "candidates": candidates, "workloadUnavailable": workload_down, "warning": warning,
    }
    recommendation_id = await store.save_recommendation(recommendation)
    await store.close_request(request_id, "COMPLETED")
    return {**recommendation, "recommendationId": recommendation_id, "algorithmVersion": scoring.ALGORITHM_VERSION}


@app.get("/api/v1/recommendations", response_model=list[RecommendationHistoryDTO])
async def get_history(admin: Admin, store: Db):
    """The last 50 recommendations of the administrator's city."""
    rows = await store.city_recommendations(own_city(admin), 50)
    # MongoDB gives back UTC dates without saying so
    return [{**row, **row["feedback"], "recommendationId": row["_id"],
             "generatedAt": row["generatedAt"].replace(tzinfo=timezone.utc)} for row in rows]


@app.get("/api/v1/recommendations/{complaint_id}", response_model=RecommendationResponseDTO)
async def get_recommendation(complaint_id: int, admin: Admin, store: Db):
    """The latest recommendation made for a complaint."""
    found = await store.latest_recommendation(complaint_id)
    if found is None:
        raise HTTPException(status.HTTP_404_NOT_FOUND, "No recommendation was made for this complaint")
    require_own_city(admin, found["cityId"])
    return {**found, "recommendationId": found["_id"]}


@app.post("/api/v1/recommendations/{recommendation_id}/feedback", response_model=FeedbackResponseDTO,
          status_code=status.HTTP_201_CREATED)
async def save_feedback(recommendation_id: str, payload: FeedbackRequestDTO, admin: Admin, store: Db):
    """Records whom the administrator chose. Choosing someone else than the first suggestion needs a reason."""
    found = await store.find_recommendation(recommendation_id)
    if found is None:
        raise HTTPException(status.HTTP_404_NOT_FOUND, "Recommendation not found")
    require_own_city(admin, found["cityId"])
    rank = events.rank_of(found, payload.selected_employee_id)
    reason = (payload.override_reason or "").strip() or None
    if rank != 1 and found["candidates"] and reason is None:
        raise HTTPException(status.HTTP_400_BAD_REQUEST, "Say why you did not choose the first suggestion")
    feedback = await store.save_feedback(recommendation_id, {
        "selectedEmployeeId": payload.selected_employee_id, "recommendedRank": rank,
        "overrideReason": reason, "administratorId": admin.id,
    })
    return {**feedback, "recommendationId": recommendation_id}


@app.get("/api/v1/models", response_model=list[ModelVersionDTO])
async def get_models(admin: Admin, store: Db):
    """The scoring versions, their weights, and how often this city followed the first suggestion of each."""
    await store.save_model_version()
    chosen: dict[str, list[bool]] = {}
    for row in await store.city_recommendations(own_city(admin), 1000):
        if row["candidates"] and "selectedEmployeeId" in row["feedback"]:
            chosen.setdefault(row["algorithmVersion"], []).append(row["feedback"]["recommendedRank"] == 1)
    return [{**model, "accuracy": sum(followed) / len(followed) if (followed := chosen.get(model["version"])) else None}
            for model in await store.model_versions()]
