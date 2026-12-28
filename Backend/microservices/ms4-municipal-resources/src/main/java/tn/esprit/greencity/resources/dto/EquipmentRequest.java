package tn.esprit.greencity.resources.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/** The city is always the administrator's own. */
public record EquipmentRequest(
        @NotBlank @Size(max = 80) String name,
        @NotBlank @Size(max = 60) String category,
        @NotNull @Positive Integer quantity) {
}
