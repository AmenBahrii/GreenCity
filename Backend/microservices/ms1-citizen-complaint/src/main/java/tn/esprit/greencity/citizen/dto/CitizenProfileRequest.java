package tn.esprit.greencity.citizen.dto;

import jakarta.validation.constraints.NotNull;

public record CitizenProfileRequest(
        @NotNull(message = "City ID is required")
        Long cityId
) {
}
