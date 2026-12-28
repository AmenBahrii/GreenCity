package tn.esprit.greencity.citizen.dto;

import tn.esprit.greencity.citizen.entity.CitizenProfile;

public record CitizenProfileResponse(
        Long id,
        String keycloakUserId,
        CityResponse city
) {
    public static CitizenProfileResponse from(CitizenProfile profile) {
        return new CitizenProfileResponse(
                profile.getId(),
                profile.getKeycloakUserId(),
                CityResponse.from(profile.getCity())
        );
    }
}
