"""MongoDB: what was asked, what was suggested, what the administrator chose and how it ended."""
import os
from datetime import datetime, timezone
from uuid import uuid4

from motor.motor_asyncio import AsyncIOMotorClient

from app.scoring import ALGORITHM_VERSION, WEIGHTS

URI = os.getenv("MONGO_URI", "mongodb://localhost:27017/greencity_ai_db")


class Store:
    def __init__(self):
        # Two seconds instead of thirty: MS1 is waiting for the answer
        self.db = AsyncIOMotorClient(URI, serverSelectionTimeoutMS=2000).get_default_database()

    async def save_model_version(self) -> None:
        await self.db.model_versions.update_one(
            {"_id": ALGORITHM_VERSION},
            {"$setOnInsert": {"description": "Weighted sum of five scores from 0 to 100", "weights": WEIGHTS,
                              "active": True, "createdAt": _now()}},
            upsert=True,
        )

    async def model_versions(self) -> list[dict]:
        return [{**row, "version": row["_id"]} async for row in self.db.model_versions.find().sort("createdAt", -1)]

    async def save_request(self, request: dict) -> str:
        request_id = str(uuid4())
        await self.db.recommendation_requests.insert_one(
            {**request, "_id": request_id, "requestedAt": _now(), "status": "PENDING"})
        return request_id

    async def close_request(self, request_id: str, status: str) -> None:
        await self.db.recommendation_requests.update_one({"_id": request_id}, {"$set": {"status": status}})

    async def save_recommendation(self, recommendation: dict) -> str:
        await self.save_model_version()
        recommendation_id = str(uuid4())
        await self.db.recommendations.insert_one(
            {**recommendation, "_id": recommendation_id, "modelVersionId": ALGORITHM_VERSION,
             "algorithmVersion": ALGORITHM_VERSION, "generatedAt": _now(), "status": "GENERATED"})
        return recommendation_id

    async def find_recommendation(self, recommendation_id: str) -> dict | None:
        return await self.db.recommendations.find_one({"_id": recommendation_id})

    async def latest_recommendation(self, complaint_id: int) -> dict | None:
        return await self.db.recommendations.find_one({"complaintId": complaint_id}, sort=[("generatedAt", -1)])

    async def save_feedback(self, recommendation_id: str, fields: dict) -> dict:
        """One feedback per recommendation; the screen and the TaskAssigned event both complete it."""
        await self.db.recommendation_feedback.update_one({"_id": recommendation_id}, {"$set": fields}, upsert=True)
        return await self.db.recommendation_feedback.find_one({"_id": recommendation_id})


def _now() -> datetime:
    return datetime.now(timezone.utc)
