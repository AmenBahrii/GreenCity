package tn.esprit.greencity.hr.dto;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import tn.esprit.greencity.hr.entity.Employee;
import tn.esprit.greencity.hr.entity.EmployeeSpecialty;
import tn.esprit.greencity.hr.entity.EmploymentStatus;
import tn.esprit.greencity.hr.entity.ExperienceLevel;

public record EmployeeResponse(
        Long id,
        String firstName,
        String lastName,
        String email,
        String phone,
        Long cityId,
        LocalDate hireDate,
        EmploymentStatus employmentStatus,
        boolean accountLinked,
        List<Skill> specialties,
        List<Shift> schedules) {

    public record Skill(Long specialtyId, String name, ExperienceLevel experienceLevel, boolean certified) {

        public static Skill from(EmployeeSpecialty link) {
            return new Skill(link.getSpecialty().getId(), link.getSpecialty().getName(),
                    link.getExperienceLevel(), link.isCertified());
        }
    }

    public record Shift(DayOfWeek workingDay, LocalTime startTime, LocalTime endTime, Integer breakDuration) {
    }

    public static EmployeeResponse from(Employee employee) {
        return new EmployeeResponse(
                employee.getId(),
                employee.getFirstName(),
                employee.getLastName(),
                employee.getEmail(),
                employee.getPhone(),
                employee.getCityId(),
                employee.getHireDate(),
                employee.getEmploymentStatus(),
                employee.getKeycloakUserId() != null,
                employee.getSpecialties().stream().map(Skill::from).toList(),
                employee.getSchedules().stream()
                        .map(s -> new Shift(s.getWorkingDay(), s.getStartTime(), s.getEndTime(), s.getBreakDuration()))
                        .toList());
    }
}
