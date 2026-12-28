package tn.esprit.greencity.citizen.dto;

import java.time.LocalDateTime;
import tn.esprit.greencity.citizen.entity.ComplaintStatus;
import tn.esprit.greencity.citizen.entity.ComplaintStatusHistory;

public record ComplaintStatusHistoryResponse(
        Long id,
        ComplaintStatus oldStatus,
        ComplaintStatus newStatus,
        String changedBy,
        String comment,
        LocalDateTime changedAt
) {
    public static ComplaintStatusHistoryResponse from(ComplaintStatusHistory history) {
        return new ComplaintStatusHistoryResponse(
                history.getId(),
                history.getOldStatus(),
                history.getNewStatus(),
                history.getChangedBy(),
                history.getComment(),
                history.getChangedAt()
        );
    }
}
