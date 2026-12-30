package tn.esprit.greencity.resources.dto;

import java.time.LocalDateTime;
import tn.esprit.greencity.resources.entity.ReservationStatus;
import tn.esprit.greencity.resources.entity.ResourceReservation;
import tn.esprit.greencity.resources.entity.ResourceType;

public record ReservationResponse(
        Long id, Long taskId, ResourceType resourceType, Long resourceId, String label, Integer quantity,
        LocalDateTime startDate, LocalDateTime endDate, ReservationStatus status) {

    public static ReservationResponse from(ResourceReservation reservation, String label) {
        return new ReservationResponse(reservation.getId(), reservation.getTaskId(), reservation.getResourceType(),
                reservation.getResourceId(), label, reservation.getQuantity(), reservation.getStartDate(),
                reservation.getEndDate(), reservation.getStatus());
    }
}
