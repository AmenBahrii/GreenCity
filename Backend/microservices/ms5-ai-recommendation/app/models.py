from typing import List, Literal, Optional

from pydantic import BaseModel, ConfigDict, Field
from pydantic.alias_generators import to_camel

Priority = Literal["LOW", "MEDIUM", "HIGH", "CRITICAL"]


class ApiModel(BaseModel):
    """snake_case in Python, camelCase in JSON."""
    model_config = ConfigDict(alias_generator=to_camel, populate_by_name=True)


class RecommendationRequestDTO(ApiModel):
    complaint_id: int
    problem_category: str
    priority: Priority
    city_id: int


class CandidateScoreDTO(ApiModel):
    employee_id: int
    employee_name: str
    rank: int
    total_score: float
    specialty_score: float
    availability_score: float
    workload_score: float
    overtime_score: float
    deadline_score: float
    explanation: str


class RecommendationResponseDTO(ApiModel):
    recommendation_id: str
    complaint_id: int
    algorithm_version: str
    candidates: List[CandidateScoreDTO]
    workload_unavailable: bool = False
    warning: Optional[str] = None


class FeedbackRequestDTO(ApiModel):
    """Why the administrator did not follow the first suggestion, if so."""
    selected_employee_id: int
    override_reason: Optional[str] = Field(default=None, max_length=500)


class FeedbackResponseDTO(ApiModel):
    recommendation_id: str
    selected_employee_id: int
    recommended_rank: Optional[int] = None
    override_reason: Optional[str] = None
    administrator_id: str
    task_outcome: Optional[str] = None


class ModelVersionDTO(ApiModel):
    version: str
    description: str
    weights: dict[str, float]
    active: bool
