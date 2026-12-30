package tn.esprit.greencity.resources.dto;

import java.time.LocalDateTime;
import tn.esprit.greencity.resources.entity.MovementType;
import tn.esprit.greencity.resources.entity.StockMovement;

public record StockMovementResponse(
        Long id, MovementType movementType, Integer quantity, LocalDateTime movementDate, Long taskId) {

    public static StockMovementResponse from(StockMovement movement) {
        return new StockMovementResponse(movement.getId(), movement.getMovementType(), movement.getQuantity(),
                movement.getMovementDate(), movement.getTaskId());
    }
}
