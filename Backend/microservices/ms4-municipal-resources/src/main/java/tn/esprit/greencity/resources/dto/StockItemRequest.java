package tn.esprit.greencity.resources.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

/** The city is always the administrator's own. */
public record StockItemRequest(
        @NotBlank @Size(max = 80) String name,
        @Size(max = 300) String description,
        @NotNull @PositiveOrZero Integer quantityAvailable,
        @NotNull @PositiveOrZero Integer minimumQuantity,
        @NotBlank @Size(max = 20) String unit) {
}
