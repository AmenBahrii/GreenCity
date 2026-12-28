package tn.esprit.greencity.hr.dto;

import jakarta.validation.constraints.NotNull;
import tn.esprit.greencity.hr.entity.ExperienceLevel;

public record EmployeeSpecialtyRequest(
        @NotNull Long specialtyId, @NotNull ExperienceLevel experienceLevel, boolean certified) {
}
