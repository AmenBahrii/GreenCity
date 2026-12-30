package tn.esprit.greencity.hr.dto;

import java.time.LocalDate;
import tn.esprit.greencity.hr.entity.LeaveRequest;
import tn.esprit.greencity.hr.entity.LeaveStatus;

public record LeaveResponse(
        Long id, Long employeeId, String employeeName, LocalDate startDate, LocalDate endDate, String reason,
        LeaveStatus status) {

    public static LeaveResponse from(LeaveRequest leave) {
        return new LeaveResponse(leave.getId(), leave.getEmployee().getId(), leave.getEmployee().fullName(),
                leave.getStartDate(), leave.getEndDate(), leave.getReason(), leave.getStatus());
    }
}
