package tn.esprit.greencity.hr.dto;

import jakarta.validation.constraints.NotNull;

public record DecisionRequest(@NotNull Boolean approved) {
}
