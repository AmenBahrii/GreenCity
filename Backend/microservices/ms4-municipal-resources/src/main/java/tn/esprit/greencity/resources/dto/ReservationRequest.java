package tn.esprit.greencity.resources.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.time.LocalDateTime;
import java.util.List;
import tn.esprit.greencity.resources.entity.ResourceType;

/**
 * Everything one task needs for one period: all of it is reserved, or nothing.
 * An empty list only gives back what the task held.
 */
public record ReservationRequest(
        @NotNull Long taskId,
        @NotNull LocalDateTime startDate,
        @NotNull LocalDateTime endDate,
        @NotNull List<@Valid Item> resources) {

    public record Item(@NotNull ResourceType resourceType, @NotNull Long resourceId, @NotNull @Positive Integer quantity) {
    }
}
