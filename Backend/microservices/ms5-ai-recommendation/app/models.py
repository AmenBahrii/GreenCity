from typing import List, Optional
from pydantic import BaseModel, Field


class RecommendationRequestDTO(BaseModel):
    complaint_id: int = Field(..., alias="complaintId")
    problem_category: str = Field(..., alias="problemCategory")
    priority: str
    city_id: int = Field(..., alias="cityId")


class CandidateScoreDTO(BaseModel):
    employee_id: int = Field(..., alias="employeeId")
    rank: int
    total_score: float = Field(..., alias="totalScore")
    specialty_score: float = Field(..., alias="specialtyScore")
    availability_score: float = Field(..., alias="availabilityScore")
    workload_score: float = Field(..., alias="workloadScore")
    overtime_score: float = Field(..., alias="overtimeScore")
    deadline_score: float = Field(..., alias="deadlineScore")
    explanation: str


class RecommendationResponseDTO(BaseModel):
    complaint_id: int = Field(..., alias="complaintId")
    algorithm_version: str = Field(..., alias="algorithmVersion")
    candidates: List[CandidateScoreDTO]
    degraded_mode: bool = Field(default=False, alias="degradedMode")
    warning: Optional[str] = None
