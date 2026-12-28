package tn.esprit.greencity.citizen.dto;

import tn.esprit.greencity.citizen.entity.City;

public record CityResponse(
        Long id,
        String name,
        String region,
        String address,
        String postalCode,
        boolean isActive
) {
    public static CityResponse from(City city) {
        return new CityResponse(
                city.getId(),
                city.getName(),
                city.getRegion(),
                city.getAddress(),
                city.getPostalCode(),
                city.isActive()
        );
    }
}
