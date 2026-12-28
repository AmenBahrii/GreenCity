package tn.esprit.greencity.operations.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDateTime;
import java.util.List;

/** Tries the reservation of a waiting task again, with the same choice or another one. An empty list needs nothing. */
public record PlanResourcesRequest(
        @NotNull LocalDateTime startDate,
        @NotNull LocalDateTime deadline,
        @NotNull List<@Valid ResourceRequest> resources) {
}
