package tn.esprit.greencity.resources.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;

/** Work on a vehicle or on equipment, which cannot be reserved while it is in progress. */
@Entity
@Table(name = "resource_maintenances")
public class ResourceMaintenance {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(name = "resource_type", nullable = false, length = 20)
    private ResourceType resourceType;

    @Column(name = "resource_id", nullable = false)
    private Long resourceId;

    @Column(nullable = false, length = 500)
    private String description;

    @Column(name = "maintenance_date", nullable = false)
    private LocalDate maintenanceDate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private MaintenanceStatus status = MaintenanceStatus.PLANNED;

    /** In dinars, known at the end. */
    @Column(precision = 10, scale = 3)
    private BigDecimal cost;

    protected ResourceMaintenance() {
    }

    public ResourceMaintenance(ResourceType resourceType, Long resourceId, String description, LocalDate maintenanceDate) {
        this.resourceType = resourceType;
        this.resourceId = resourceId;
        this.description = description;
        this.maintenanceDate = maintenanceDate;
    }

    public void changeStatus(MaintenanceStatus status, BigDecimal cost) {
        this.status = status;
        if (cost != null) {
            this.cost = cost;
        }
    }

    public Long getId() {
        return id;
    }

    public ResourceType getResourceType() {
        return resourceType;
    }

    public Long getResourceId() {
        return resourceId;
    }

    public String getDescription() {
        return description;
    }

    public LocalDate getMaintenanceDate() {
        return maintenanceDate;
    }

    public MaintenanceStatus getStatus() {
        return status;
    }

    public BigDecimal getCost() {
        return cost;
    }
}
