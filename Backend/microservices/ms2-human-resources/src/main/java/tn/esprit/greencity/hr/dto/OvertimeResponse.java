package tn.esprit.greencity.hr.dto;

import java.time.LocalDate;
import tn.esprit.greencity.hr.entity.OvertimeRecord;

public record OvertimeResponse(
        Long id, Long employeeId, String employeeName, LocalDate date, Double hours, String reason, boolean approved) {

    public static OvertimeResponse from(OvertimeRecord record) {
        return new OvertimeResponse(record.getId(), record.getEmployee().getId(), record.getEmployee().fullName(),
                record.getDate(), record.getHours(), record.getReason(), record.isApproved());
    }
}
