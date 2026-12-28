package tn.esprit.greencity.operations.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** A comment is required when the work is sent back. */
public record VerifyTaskRequest(@NotNull Boolean approved, @Size(max = 500) String comment) {
}
