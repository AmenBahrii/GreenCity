import time

import pytest

from tests.support import BODY, OTHER_KEY, client, recommend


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
