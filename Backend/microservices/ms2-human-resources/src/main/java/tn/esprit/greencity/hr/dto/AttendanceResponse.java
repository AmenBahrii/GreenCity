package tn.esprit.greencity.hr.dto;

import java.time.LocalDate;
import java.time.LocalTime;
import tn.esprit.greencity.hr.entity.Attendance;
import tn.esprit.greencity.hr.entity.AttendanceStatus;
import tn.esprit.greencity.hr.entity.Employee;

/** "status" is null for somebody expected today who has not checked in yet, and for a day off. */
public record AttendanceResponse(
        Long employeeId, String employeeName, LocalDate date, LocalTime checkIn, LocalTime checkOut,
        Double workedHours, Double overtimeHours, AttendanceStatus status) {

    public static AttendanceResponse from(Attendance attendance) {
        return new AttendanceResponse(attendance.getEmployee().getId(), attendance.getEmployee().fullName(),
                attendance.getDate(), attendance.getCheckIn(), attendance.getCheckOut(), attendance.getWorkedHours(),
                attendance.getOvertimeHours(), attendance.getAttendanceStatus());
    }

    public static AttendanceResponse without(Employee employee, LocalDate date, AttendanceStatus status) {
        return new AttendanceResponse(employee.getId(), employee.fullName(), date, null, null, null, null, status);
    }
}
