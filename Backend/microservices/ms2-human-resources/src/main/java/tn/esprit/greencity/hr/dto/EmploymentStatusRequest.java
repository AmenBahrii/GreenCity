package tn.esprit.greencity.hr.dto;

import jakarta.validation.constraints.NotNull;
import tn.esprit.greencity.hr.entity.EmploymentStatus;

public record EmploymentStatusRequest(@NotNull EmploymentStatus status) {
}
