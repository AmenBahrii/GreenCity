package tn.esprit.greencity.citizen.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CityRequest(
        @NotBlank(message = "City name is required")
        @Size(max = 120, message = "City name must not exceed 120 characters")
        String name,

        @NotBlank(message = "Region is required")
        @Size(max = 120, message = "Region must not exceed 120 characters")
        String region,

        @NotBlank(message = "Address is required")
        @Size(max = 255, message = "Address must not exceed 255 characters")
        String address,

        @NotBlank(message = "Postal code is required")
        @Size(max = 20, message = "Postal code must not exceed 20 characters")
        String postalCode
) {
}
