package tn.esprit.greencity.resources.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import java.math.BigDecimal;
import tn.esprit.greencity.resources.entity.MaintenanceStatus;

public record MaintenanceUpdateRequest(
        @NotNull MaintenanceStatus status, @PositiveOrZero @DecimalMax("9999999") BigDecimal cost) {
}
