import asyncio

import pytest

from app import events
from app.clients import ServiceDown
from tests.support import client, headers, recommend


def feedback(id="r1", **body):
    return client.post(f"/api/v1/recommendations/{id}/feedback", json=body, headers=headers())


def test_ranks_the_available_employees_with_the_callers_token(services, store):
    answer = recommend()
    assert answer.status_code == 200
    body = answer.json()
    assert [c["employeeId"] for c in body["candidates"]] == [2, 1]
    assert body["candidates"][0]["employeeName"] == "E2 Test"
    assert body["workloadUnavailable"] is False and body["warning"] is None
    assert {call[0] for call in services["calls"]} == {"ms2-human-resources", "ms3-field-operations"}
    assert all(call[3].count(".") == 2 for call in services["calls"])
    assert store.requests["q"]["status"] == "COMPLETED"


def test_ms2_down_is_503_and_nothing_is_invented(services, store):
    services["ms2-human-resources"] = ServiceDown("down")
    answer = recommend()
    assert answer.status_code == 503 and "MS2" in answer.json()["detail"]
    assert store.recommendations == {} and store.requests["q"]["status"] == "FAILED"


def test_ms3_down_ranks_without_the_workload_and_says_so(services):
    services["ms3-field-operations"] = ServiceDown("down")
    body = recommend().json()
    assert body["workloadUnavailable"] is True and "MS3" in body["warning"]
    assert body["candidates"][0]["workloadScore"] == 100
    assert "workload unknown" in body["candidates"][0]["explanation"]


def test_nobody_free(services):
    services["ms2-human-resources"] = []
    body = recommend().json()
    assert body["candidates"] == [] and "No employee" in body["warning"]


def test_saved_recommendation_can_be_read_again_by_the_city_only():
    assert client.get("/api/v1/recommendations/1", headers=headers()).status_code == 404
    made = recommend().json()
    assert client.get("/api/v1/recommendations/1", headers=headers()).json()["recommendationId"] == made["recommendationId"]
    assert client.get("/api/v1/recommendations/1", headers=headers(city_id=2)).status_code == 403


def test_feedback_needs_a_reason_when_the_first_choice_is_not_followed():
    recommend()
    assert feedback(selectedEmployeeId=2).json()["recommendedRank"] == 1
    assert feedback(selectedEmployeeId=1).status_code == 400
    assert feedback(selectedEmployeeId=1, overrideReason="  ").status_code == 400
    other = feedback(selectedEmployeeId=1, overrideReason="Knows the street")
    assert other.status_code == 201 and other.json()["recommendedRank"] == 2
    assert feedback("unknown", selectedEmployeeId=1).status_code == 404


@pytest.mark.parametrize("on_time, outcome", [(True, "COMPLETED_ON_TIME"), (False, "COMPLETED_LATE")])
def test_events_complete_the_feedback_without_losing_the_reason(store, on_time, outcome):
    recommend()
    feedback(selectedEmployeeId=1, overrideReason="Knows the street")
    task = {"complaintId": 1, "employeeId": 1, "changedBy": "user-1", "onTime": on_time}
    for kind in ("TaskAssigned", "TaskCompleted", "TaskCompleted"):
        asyncio.run(events.handle({"eventType": kind, "payload": task}, store))
    assert store.feedback["r1"] == {
        "selectedEmployeeId": 1, "recommendedRank": 2, "overrideReason": "Knows the street",
        "administratorId": "user-1", "taskOutcome": outcome,
    }


def test_event_of_a_complaint_without_recommendation_is_ignored(store):
    asyncio.run(events.handle({"eventType": "TaskCompleted", "payload": {"complaintId": 9, "onTime": True}}, store))
    assert store.feedback == {}


def test_unknown_priority_is_refused():
    body = {"complaintId": 1, "problemCategory": "OTHER", "priority": "URGENT", "cityId": 1}
    assert client.post("/api/v1/recommendations/employees", json=body, headers=headers()).status_code == 422


def test_task_without_complaint_is_ignored_and_a_cancelled_one_remembered(store):
    recommend()
    for complaint in (None, 1):
        task = {"complaintId": complaint, "reason": "Duplicate"}
        asyncio.run(events.handle({"eventType": "TaskCancelled", "payload": task}, store))
    assert store.feedback == {"r1": {"taskOutcome": "CANCELLED"}}


def test_history_shows_the_choice_to_the_city_only():
    recommend()
    recommend()
    feedback("r1", selectedEmployeeId=1, overrideReason="Knows the street")
    newest, oldest = client.get("/api/v1/recommendations", headers=headers()).json()
    assert newest["selectedEmployeeId"] is None and newest["generatedAt"] == "2027-01-04T09:00:00Z"
    assert (oldest["recommendedRank"], oldest["overrideReason"]) == (2, "Knows the street")
    assert client.get("/api/v1/recommendations", headers=headers(city_id=2)).json() == []
    assert client.get("/api/v1/recommendations", headers=headers(roles=("EMPLOYEE",))).status_code == 403
    assert client.get("/api/v1/recommendations", headers=headers(city_id=None)).status_code == 403


def test_accuracy_is_how_often_the_first_suggestion_was_followed():
    def accuracy():
        return client.get("/api/v1/models", headers=headers()).json()[0]["accuracy"]

    recommend()
    assert accuracy() is None
    feedback("r1", selectedEmployeeId=2)
    assert accuracy() == 1
    recommend()
    feedback("r2", selectedEmployeeId=1, overrideReason="Knows the street")
    assert accuracy() == 0.5
