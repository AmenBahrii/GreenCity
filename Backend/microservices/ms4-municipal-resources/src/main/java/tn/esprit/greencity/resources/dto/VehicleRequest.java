package tn.esprit.greencity.resources.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import tn.esprit.greencity.resources.entity.VehicleType;

/** The city is always the administrator's own. */
public record VehicleRequest(
        @NotBlank @Size(max = 30) String registrationNumber,
        @NotNull VehicleType type,
        @NotBlank @Size(max = 60) String brand,
        @NotBlank @Size(max = 60) String model,
        @Positive Integer capacity) {
}
