package tn.esprit.greencity.operations.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDateTime;

/** Work really done during a task, for example 120 kg of waste collected. */
@Entity
@Table(name = "operation_records")
public class OperationRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "task_id", nullable = false)
    private Task task;

    @Enumerated(EnumType.STRING)
    @Column(name = "operation_type", nullable = false, length = 30)
    private OperationType operationType;

    @Column(name = "performed_at", nullable = false)
    private LocalDateTime performedAt;

    @Column(nullable = false)
    private Double quantity;

    @Column(nullable = false, length = 20)
    private String unit;

    @Column(name = "materials_used", length = 300)
    private String materialsUsed;

    @Column(length = 1000)
    private String notes;

    protected OperationRecord() {
    }

    OperationRecord(Task task, OperationType operationType, Double quantity, String unit, String materialsUsed, String notes) {
        this.task = task;
        this.operationType = operationType;
        this.performedAt = LocalDateTime.now();
        this.quantity = quantity;
        this.unit = unit;
        this.materialsUsed = materialsUsed;
        this.notes = notes;
    }

    public Long getId() {
        return id;
    }

    public OperationType getOperationType() {
        return operationType;
    }

    public LocalDateTime getPerformedAt() {
        return performedAt;
    }

    public Double getQuantity() {
        return quantity;
    }

    public String getUnit() {
        return unit;
    }

    public String getMaterialsUsed() {
        return materialsUsed;
    }

    public String getNotes() {
        return notes;
    }
}
