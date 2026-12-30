package tn.esprit.greencity.operations.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDateTime;
import tn.esprit.greencity.operations.entity.OperationType;
import tn.esprit.greencity.operations.entity.Priority;

/** Work the city plans itself, without a complaint. The city is always the administrator's own. */
public record CreateTaskRequest(
        @NotBlank @Size(max = 200) String title,
        @NotBlank @Size(max = 2000) String description,
        @NotNull OperationType operationType,
        @NotNull Priority priority,
        @DecimalMin("-90") @DecimalMax("90") Double latitude,
        @DecimalMin("-180") @DecimalMax("180") Double longitude,
        @NotNull @Future LocalDateTime deadline) {
}
