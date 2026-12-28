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

@Entity
@Table(name = "task_evidence")
public class TaskEvidence {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "task_id", nullable = false)
    private Task task;

    /** Id of an Employee in MS2. */
    @Column(name = "employee_id", nullable = false)
    private Long employeeId;

    @Column(name = "file_url", nullable = false, length = 500)
    private String fileUrl;

    @Enumerated(EnumType.STRING)
    @Column(name = "evidence_type", nullable = false, length = 20)
    private EvidenceType evidenceType;

    @Column(name = "uploaded_at", nullable = false)
    private LocalDateTime uploadedAt;

    protected TaskEvidence() {
    }

    TaskEvidence(Task task, Long employeeId, String fileUrl, EvidenceType evidenceType) {
        this.task = task;
        this.employeeId = employeeId;
        this.fileUrl = fileUrl;
        this.evidenceType = evidenceType;
        this.uploadedAt = LocalDateTime.now();
    }

    public Long getId() {
        return id;
    }

    public Long getEmployeeId() {
        return employeeId;
    }

    public String getFileUrl() {
        return fileUrl;
    }

    public EvidenceType getEvidenceType() {
        return evidenceType;
    }

    public LocalDateTime getUploadedAt() {
        return uploadedAt;
    }
}
