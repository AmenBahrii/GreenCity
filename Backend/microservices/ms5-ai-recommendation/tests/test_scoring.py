from datetime import date

from app.scoring import WEIGHTS, rank
from tests.support import employee

MONDAY = date(2027, 1, 4)
WASTE = "Waste collection"


def order(employees, workload=None, category="OVERFLOWING_BIN", priority="HIGH"):
    return [c["employeeId"] for c in rank(employees, workload or {}, category, priority, MONDAY)]


def test_weights_add_up_to_one():
    assert round(sum(WEIGHTS.values()), 6) == 1


def test_perfect_candidate_scores_100():
    best = rank([employee(1, (WASTE, "SENIOR", True))], {}, "OVERFLOWING_BIN", "HIGH", MONDAY)[0]
    assert best["totalScore"] == 100 and best["rank"] == 1
    assert best["explanation"] == "Waste collection: senior, certified, free today, 0 active tasks, 0 h of overtime in 30 days"


def test_right_specialty_wins_then_experience():
    people = [employee(1, ("Tree care", "SENIOR", True)), employee(2, (WASTE, "JUNIOR", False)),
              employee(3, (WASTE, "SENIOR", False))]
    assert order(people) == [3, 2, 1]
    assert order(people, category="DAMAGED_TREE")[0] == 1


def test_busy_tired_or_late_employees_go_down():
    skill = (WASTE, "SENIOR", True)
    assert order([employee(1, skill), employee(2, skill)], {1: {"activeTasks": 2, "dueSoon": 1}}) == [2, 1]
    assert order([employee(1, skill, overtime=10), employee(2, skill)]) == [2, 1]
    assert order([employee(1, skill, day="2027-01-08"), employee(2, skill, day="2027-01-05")]) == [2, 1]


def test_free_only_after_the_deadline_is_said():
    late = employee(1, (WASTE, "SENIOR", True), day="2027-01-06")
    critical = rank([late], {}, "OVERFLOWING_BIN", "CRITICAL", MONDAY)[0]
    assert critical["deadlineScore"] == 0 and "not free before the deadline" in critical["explanation"]
    assert rank([late], {}, "OVERFLOWING_BIN", "HIGH", MONDAY)[0]["deadlineScore"] == 100


def test_scores_never_go_below_zero():
    worst = rank([employee(1, overtime=99)], {1: {"activeTasks": 50, "dueSoon": 50}}, "OVERFLOWING_BIN", "LOW", MONDAY)[0]
    assert worst["workloadScore"] == worst["overtimeScore"] == worst["deadlineScore"] == worst["specialtyScore"] == 0


def test_unknown_category_needs_no_specialty_and_ties_are_stable():
    assert order([employee(i) for i in (4, 2, 3, 1)], category="OTHER") == [1, 2, 3]
