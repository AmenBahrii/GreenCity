package tn.esprit.greencity.operations.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDateTime;
import java.util.List;

/** The vehicles and equipment, if any, are reserved from the start date to the deadline. */
public record AssignTaskRequest(
        @NotNull Long employeeId,
        @NotNull LocalDateTime startDate,
        @NotNull LocalDateTime deadline,
        @NotNull List<@Valid ResourceRequest> resources) {
}
