"""Compares employees with a transparent weighted score. No learning is involved: every number can be explained."""
from datetime import date, timedelta
from typing import Any

ALGORITHM_VERSION = "v1.0-weighted-scoring"
WEIGHTS = {"specialty": 0.40, "availability": 0.20, "workload": 0.20, "deadline": 0.10, "overtime": 0.10}
TOP = 3

# Problem category (MS1) -> specialty name (MS2). A category missing here needs no particular specialty
SPECIALTY_FOR = {
    "ILLEGAL_DUMPING": "Waste collection",
    "OVERFLOWING_BIN": "Waste collection",
    "DAMAGED_TREE": "Tree care",
    "ROAD_DAMAGE": "Road repair",
    "STREET_CLEANING": "Street cleaning",
    "WATER_LEAK": "Water network",
}
LEVEL_SCORE = {"JUNIOR": 60, "INTERMEDIATE": 75, "SENIOR": 90}
CERTIFIED_BONUS = 10
NEUTRAL = 50

# Same delays as the task deadlines set by MS3
DAYS_ALLOWED = {"CRITICAL": 1, "HIGH": 3, "MEDIUM": 7, "LOW": 14}


def rank(employees: list[dict], workload: dict[int, dict], category: str, priority: str, today: date,
         workload_known: bool = True) -> list[dict[str, Any]]:
    scored = [_score(e, workload.get(e["employeeId"], {}), category, priority, today, workload_known)
              for e in employees]
    # The id settles ties, so the same data always gives the same order
    scored.sort(key=lambda c: (-c["totalScore"], c["employeeId"]))
    return [{**candidate, "rank": position} for position, candidate in enumerate(scored[:TOP], start=1)]


def _score(employee: dict, tasks: dict, category: str, priority: str, today: date, workload_known: bool) -> dict:
    active, due_soon = tasks.get("activeTasks", 0), tasks.get("dueSoon", 0)
    overtime = employee["overtimeHours"]
    free_on = date.fromisoformat(employee["availableOn"])
    wait = (free_on - today).days
    in_time = free_on <= today + timedelta(days=DAYS_ALLOWED[priority])

    specialty, skill_text = _specialty(employee["specialties"], category)
    scores = {
        "specialty": specialty,
        "availability": max(0, 100 - 15 * wait),
        "workload": max(0, 100 - 20 * active),
        "deadline": max(0, 100 - 25 * due_soon) if in_time else 0,
        "overtime": max(0, 100 - 5 * overtime),
    }
    explanation = [
        skill_text,
        "free today" if wait == 0 else f"free on {free_on.isoformat()}",
        f"{active} active task{'' if active == 1 else 's'}" if workload_known else "workload unknown",
        f"{overtime:g} h of overtime in 30 days",
    ]
    if not in_time:
        explanation.append("not free before the deadline")
    return {
        "employeeId": employee["employeeId"],
        "employeeName": f"{employee['firstName']} {employee['lastName']}",
        "totalScore": round(sum(WEIGHTS[name] * score for name, score in scores.items()), 1),
        **{f"{name}Score": round(score, 1) for name, score in scores.items()},
        "explanation": ", ".join(explanation),
    }


def _specialty(specialties: list[dict], category: str) -> tuple[float, str]:
    wanted = SPECIALTY_FOR.get(category)
    if wanted is None:
        return NEUTRAL, "No particular specialty needed"
    for skill in specialties:
        if skill["name"].lower() == wanted.lower():
            certified = skill["certified"]
            level = skill["experienceLevel"]
            text = f"{wanted}: {level.lower()}{', certified' if certified else ''}"
            return LEVEL_SCORE[level] + (CERTIFIED_BONUS if certified else 0), text
    return 0, f"No {wanted.lower()} specialty"
