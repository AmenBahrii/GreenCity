package tn.esprit.greencity.citizen.dto;

import tn.esprit.greencity.citizen.entity.Priority;

public record ValidateComplaintRequest(
        Priority priority
) {
}
