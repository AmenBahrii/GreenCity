package tn.esprit.greencity.citizen.dto;

import java.time.LocalDateTime;
import tn.esprit.greencity.citizen.entity.Complaint;
import tn.esprit.greencity.citizen.entity.ComplaintStatus;
import tn.esprit.greencity.citizen.entity.Priority;
import tn.esprit.greencity.citizen.entity.ProblemCategory;

public record ComplaintResponse(
        Long id,
        String citizenKeycloakId,
        Long cityId,
        String cityName,
        ProblemCategory category,
        String title,
        String description,
        Double latitude,
        Double longitude,
        Priority priority,
        ComplaintStatus status,
        String validatedBy,
        LocalDateTime createdAt,
        LocalDateTime validatedAt
) {
    public static ComplaintResponse from(Complaint complaint) {
        return new ComplaintResponse(
                complaint.getId(),
                complaint.getCitizenKeycloakId(),
                complaint.getCity().getId(),
                complaint.getCity().getName(),
                complaint.getCategory(),
                complaint.getTitle(),
                complaint.getDescription(),
                complaint.getLatitude(),
                complaint.getLongitude(),
                complaint.getPriority(),
                complaint.getStatus(),
                complaint.getValidatedBy(),
                complaint.getCreatedAt(),
                complaint.getValidatedAt()
        );
    }
}
