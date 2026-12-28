package tn.esprit.greencity.resources.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import tn.esprit.greencity.resources.entity.ResourceStatus;
import tn.esprit.greencity.resources.entity.Vehicle;
import tn.esprit.greencity.resources.entity.VehicleType;

/** "freeForPeriod" is present only when the request names a period. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record VehicleResponse(
        Long id, String registrationNumber, VehicleType type, String brand, String model,
        Integer capacity, ResourceStatus status, Long cityId, Boolean freeForPeriod) {

    public static VehicleResponse from(Vehicle vehicle, Boolean freeForPeriod) {
        return new VehicleResponse(vehicle.getId(), vehicle.getRegistrationNumber(), vehicle.getType(),
                vehicle.getBrand(), vehicle.getModel(), vehicle.getCapacity(), vehicle.getStatus(),
                vehicle.getCityId(), freeForPeriod);
    }
}
