package tn.esprit.greencity.hr.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import java.time.DayOfWeek;
import java.time.LocalTime;

public record WorkScheduleRequest(
        @NotNull DayOfWeek workingDay,
        @NotNull LocalTime startTime,
        @NotNull LocalTime endTime,
        @NotNull @PositiveOrZero Integer breakDuration) {
}
