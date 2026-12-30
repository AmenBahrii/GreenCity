package tn.esprit.greencity.operations.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import tn.esprit.greencity.operations.entity.OperationType;

public record OperationRequest(
        @NotNull OperationType operationType,
        @NotNull @Positive Double quantity,
        @NotBlank @Size(max = 20) String unit,
        @Size(max = 300) String materialsUsed,
        @Size(max = 1000) String notes) {
}
