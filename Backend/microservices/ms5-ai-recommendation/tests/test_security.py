import time
from types import SimpleNamespace

import jwt
import pytest
from cryptography.hazmat.primitives.asymmetric import rsa
from fastapi.testclient import TestClient

from app import security
from app.main import app

KEYCLOAK_KEY = rsa.generate_private_key(public_exponent=65537, key_size=2048)
OTHER_KEY = rsa.generate_private_key(public_exponent=65537, key_size=2048)
BODY = {"complaintId": 1, "problemCategory": "OVERFLOWING_BIN", "priority": "HIGH", "cityId": 1}

# Without "with", TestClient does not run the start-up code, so no Eureka is needed
client = TestClient(app)


@pytest.fixture(autouse=True)
def fake_keycloak(monkeypatch):
    monkeypatch.setattr(
        security, "keys",
        SimpleNamespace(get_signing_key_from_jwt=lambda token: SimpleNamespace(key=KEYCLOAK_KEY.public_key())),
    )


def recommend(roles=("ADMIN",), city_id=1, key=KEYCLOAK_KEY, **claims):
    payload = {
        "sub": "user-1", "iss": security.ISSUER, "exp": time.time() + 300,
        "realm_access": {"roles": list(roles)}, "city_id": city_id, **claims,
    }
    token = jwt.encode(payload, key, algorithm="RS256")
    return client.post("/api/v1/recommendations/employees", json=BODY, headers={"Authorization": f"Bearer {token}"})


def test_hello_and_health_need_no_token():
    assert client.get("/hello").status_code == 200
    assert client.get("/health").status_code == 200


def test_missing_token_is_401():
    assert client.post("/api/v1/recommendations/employees", json=BODY).status_code == 401


def test_admin_of_the_city_is_accepted():
    assert recommend().status_code == 200
    assert recommend(roles=("CITIZEN", "ADMIN")).status_code == 200


@pytest.mark.parametrize("bad", [
    {"key": OTHER_KEY},
    {"exp": time.time() - 300},
    {"iss": "http://elsewhere/realms/greencity"},
])
def test_forged_expired_or_foreign_token_is_401(bad):
    assert recommend(**bad).status_code == 401


@pytest.mark.parametrize("wrong", [
    {"roles": ("CITIZEN",)}, {"roles": ("EMPLOYEE",)}, {"roles": ()}, {"city_id": 2}, {"city_id": None},
])
def test_other_roles_and_other_cities_are_403(wrong):
    assert recommend(**wrong).status_code == 403
