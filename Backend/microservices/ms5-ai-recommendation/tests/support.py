import time
from datetime import datetime

import jwt
from cryptography.hazmat.primitives.asymmetric import rsa
from fastapi.testclient import TestClient

from app import security
from app.main import app

KEYCLOAK_KEY = rsa.generate_private_key(public_exponent=65537, key_size=2048)
OTHER_KEY = rsa.generate_private_key(public_exponent=65537, key_size=2048)
BODY = {"complaintId": 1, "problemCategory": "OVERFLOWING_BIN", "priority": "HIGH", "cityId": 1}

# Without "with", TestClient does not run the start-up code, so no Eureka or RabbitMQ is needed
client = TestClient(app)


def headers(roles=("ADMIN",), city_id=1, key=KEYCLOAK_KEY, **claims):
    payload = {
        "sub": "user-1", "iss": security.ISSUER, "exp": time.time() + 300,
        "realm_access": {"roles": list(roles)}, "city_id": city_id, **claims,
    }
    return {"Authorization": f"Bearer {jwt.encode(payload, key, algorithm='RS256')}"}


def recommend(**token):
    return client.post("/api/v1/recommendations/employees", json=BODY, headers=headers(**token))


def employee(id, *skills, day="2027-01-04", overtime=0.0):
    return {
        "employeeId": id, "firstName": f"E{id}", "lastName": "Test", "availableOn": day, "overtimeHours": overtime,
        "specialties": [{"name": n, "experienceLevel": level, "certified": c} for n, level, c in skills],
    }


class FakeStore:
    """Same methods as Store, in memory."""

    def __init__(self):
        self.requests, self.recommendations, self.feedback = {}, {}, {}

    async def save_request(self, request):
        self.requests["q"] = {**request, "status": "PENDING"}
        return "q"

    async def close_request(self, request_id, status):
        self.requests[request_id]["status"] = status

    async def save_recommendation(self, recommendation):
        id = f"r{len(self.recommendations) + 1}"
        self.recommendations[id] = {**recommendation, "_id": id, "algorithmVersion": "v1",
                                    "generatedAt": datetime(2027, 1, 4, 9, 0)}
        return id

    async def find_recommendation(self, id):
        return self.recommendations.get(id)

    async def latest_recommendation(self, complaint_id):
        return next((r for r in reversed(self.recommendations.values()) if r["complaintId"] == complaint_id), None)

    async def city_recommendations(self, city_id, limit):
        rows = [r for r in reversed(self.recommendations.values()) if r["cityId"] == city_id]
        return [{**r, "feedback": self.feedback.get(r["_id"], {})} for r in rows[:limit]]

    async def save_model_version(self):
        pass

    async def model_versions(self):
        return [{"version": "v1", "modelName": "Employees", "algorithmType": "WEIGHTED_SCORING", "description": "d",
                 "weights": {}, "active": True}]

    async def save_feedback(self, id, fields):
        self.feedback.setdefault(id, {}).update(fields)
        return self.feedback[id]
