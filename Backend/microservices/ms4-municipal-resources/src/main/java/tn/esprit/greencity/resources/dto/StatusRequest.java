package tn.esprit.greencity.resources.dto;

import jakarta.validation.constraints.NotNull;
import tn.esprit.greencity.resources.entity.ResourceStatus;

public record StatusRequest(@NotNull ResourceStatus status) {
}
