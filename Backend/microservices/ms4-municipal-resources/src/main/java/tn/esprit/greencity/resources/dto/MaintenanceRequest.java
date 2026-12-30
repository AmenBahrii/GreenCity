package tn.esprit.greencity.resources.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import tn.esprit.greencity.resources.entity.ResourceType;

public record MaintenanceRequest(
        @NotNull ResourceType resourceType,
        @NotNull Long resourceId,
        @NotBlank @Size(max = 500) String description,
        @NotNull LocalDate maintenanceDate) {
}
