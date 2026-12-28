package tn.esprit.greencity.citizen.dto;

import java.time.LocalDateTime;
import java.util.List;
import tn.esprit.greencity.citizen.entity.Complaint;
import tn.esprit.greencity.citizen.entity.ComplaintStatus;
import tn.esprit.greencity.citizen.entity.Priority;
import tn.esprit.greencity.citizen.entity.ProblemCategory;

public record ComplaintDetailResponse(
        Long id,
        String citizenKeycloakId,
        CityResponse city,
        ProblemCategory category,
        String title,
        String description,
        Double latitude,
        Double longitude,
        Priority priority,
        ComplaintStatus status,
        String validatedBy,
        LocalDateTime createdAt,
        LocalDateTime validatedAt,
        List<AttachmentResponse> attachments,
        List<ComplaintStatusHistoryResponse> history
) {
    public static ComplaintDetailResponse from(Complaint complaint) {
        List<AttachmentResponse> attachmentResponses = complaint.getAttachments().stream()
                .map(AttachmentResponse::from)
                .toList();
        List<ComplaintStatusHistoryResponse> historyResponses = complaint.getStatusHistory().stream()
                .map(ComplaintStatusHistoryResponse::from)
                .toList();
        return new ComplaintDetailResponse(
                complaint.getId(),
                complaint.getCitizenKeycloakId(),
                CityResponse.from(complaint.getCity()),
                complaint.getCategory(),
                complaint.getTitle(),
                complaint.getDescription(),
                complaint.getLatitude(),
                complaint.getLongitude(),
                complaint.getPriority(),
                complaint.getStatus(),
                complaint.getValidatedBy(),
                complaint.getCreatedAt(),
                complaint.getValidatedAt(),
                attachmentResponses,
                historyResponses
        );
    }
}
