package tn.esprit.greencity.citizen.dto;

import java.time.LocalDateTime;
import tn.esprit.greencity.citizen.entity.ReportAttachment;

public record AttachmentResponse(
        Long id,
        Long complaintId,
        String fileUrl,
        String fileType,
        LocalDateTime uploadedAt
) {
    public static AttachmentResponse from(ReportAttachment attachment) {
        return new AttachmentResponse(
                attachment.getId(),
                attachment.getComplaint().getId(),
                attachment.getFileUrl(),
                attachment.getFileType(),
                attachment.getUploadedAt()
        );
    }
}
