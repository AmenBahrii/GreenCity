from types import SimpleNamespace

import pytest

from app import clients, security
from app.main import app, get_store
from tests.support import KEYCLOAK_KEY, FakeStore, employee


@pytest.fixture(autouse=True)
def fake_keycloak(monkeypatch):
    monkeypatch.setattr(
        security, "keys",
        SimpleNamespace(get_signing_key_from_jwt=lambda token: SimpleNamespace(key=KEYCLOAK_KEY.public_key())),
    )


@pytest.fixture(autouse=True)
def store():
    fake = FakeStore()
    app.dependency_overrides[get_store] = lambda: fake
    yield fake
    app.dependency_overrides.clear()


@pytest.fixture(autouse=True)
def services(monkeypatch):
    """What MS2 and MS3 answer; an exception means the service is down."""
    answers = {
        "ms2-human-resources": [employee(1), employee(2, ("Waste collection", "SENIOR", True))],
        "ms3-field-operations": [{"employeeId": 2, "activeTasks": 1, "dueSoon": 0}],
        "calls": [],
    }

    async def get_json(service, path, token, params=None):
        answers["calls"].append((service, path, params, token))
        if isinstance(answers[service], Exception):
            raise answers[service]
        return answers[service]

    monkeypatch.setattr(clients, "get_json", get_json)
    return answers
