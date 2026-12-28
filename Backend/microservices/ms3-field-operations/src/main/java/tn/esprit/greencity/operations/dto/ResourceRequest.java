package tn.esprit.greencity.operations.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import tn.esprit.greencity.operations.entity.ResourceType;
import tn.esprit.greencity.operations.entity.TaskResource;

public record ResourceRequest(
        @NotNull ResourceType resourceType, @NotNull Long resourceId, @NotNull @Positive Integer quantity) {

    public TaskResource toEntity() {
        return new TaskResource(resourceType, resourceId, quantity);
    }
}
