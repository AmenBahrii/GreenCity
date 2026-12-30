package tn.esprit.greencity.resources.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import tn.esprit.greencity.resources.entity.BinCondition;

/** What a sensor, or somebody passing by, reports. Without a condition the last one stays. */
public record BinTelemetryRequest(@NotNull @Min(0) @Max(100) Integer fillLevel, BinCondition condition) {
}
