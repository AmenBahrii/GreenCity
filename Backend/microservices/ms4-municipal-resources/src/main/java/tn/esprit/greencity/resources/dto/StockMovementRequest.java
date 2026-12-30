package tn.esprit.greencity.resources.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import tn.esprit.greencity.resources.entity.MovementType;

/** "taskId" is required for an employee, who may only take material for their own task. */
public record StockMovementRequest(
        @NotNull MovementType movementType, @NotNull @Positive @Max(1_000_000) Integer quantity, Long taskId) {
}
