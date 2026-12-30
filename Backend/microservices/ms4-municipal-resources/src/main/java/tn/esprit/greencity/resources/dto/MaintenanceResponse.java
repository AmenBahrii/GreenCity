package tn.esprit.greencity.resources.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import tn.esprit.greencity.resources.entity.MaintenanceStatus;
import tn.esprit.greencity.resources.entity.ResourceMaintenance;
import tn.esprit.greencity.resources.entity.ResourceType;

public record MaintenanceResponse(
        Long id, ResourceType resourceType, Long resourceId, String resourceLabel, String description,
        LocalDate maintenanceDate, MaintenanceStatus status, BigDecimal cost) {

    public static MaintenanceResponse from(ResourceMaintenance maintenance, String resourceLabel) {
        return new MaintenanceResponse(maintenance.getId(), maintenance.getResourceType(), maintenance.getResourceId(),
                resourceLabel, maintenance.getDescription(), maintenance.getMaintenanceDate(), maintenance.getStatus(),
                maintenance.getCost());
    }
}
