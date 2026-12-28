package tn.esprit.greencity.operations.dto;

import jakarta.validation.constraints.NotNull;
import tn.esprit.greencity.operations.entity.TaskStatus;

public record ChangeStatusRequest(@NotNull TaskStatus status) {
}
