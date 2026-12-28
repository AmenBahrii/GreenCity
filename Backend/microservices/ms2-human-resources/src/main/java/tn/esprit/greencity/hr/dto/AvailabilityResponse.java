package tn.esprit.greencity.hr.dto;

import java.time.LocalDate;
import java.util.List;

/** An active employee and the first day they can work, with what MS5 needs to compare candidates. */
public record AvailabilityResponse(
        Long employeeId,
        String firstName,
        String lastName,
        LocalDate availableOn,
        double overtimeHours,
        List<EmployeeResponse.Skill> specialties) {
}
