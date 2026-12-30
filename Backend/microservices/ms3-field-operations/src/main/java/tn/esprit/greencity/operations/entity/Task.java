package tn.esprit.greencity.operations.entity;

import jakarta.persistence.CascadeType;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Entity
@Table(name = "tasks")
public class Task {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Refuses the second of two simultaneous changes. */
    @Version
    private Long version;

    /** Id of a Complaint in MS1: one task per complaint, even if its event arrives twice. */
    @Column(name = "complaint_id", unique = true)
    private Long complaintId;

    /** Id of a City in MS1. */
    @Column(name = "city_id", nullable = false)
    private Long cityId;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(nullable = false, length = 2000)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "operation_type", nullable = false, length = 30)
    private OperationType operationType;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Priority priority;

    private Double latitude;

    private Double longitude;

    @Column(name = "start_date")
    private LocalDateTime startDate;

    @Column(nullable = false)
    private LocalDateTime deadline;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private TaskStatus status = TaskStatus.PENDING_ASSIGNMENT;

    @OneToMany(mappedBy = "task", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id")
    private List<TaskAssignment> assignments = new ArrayList<>();

    @OneToMany(mappedBy = "task", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id")
    private List<TaskEvidence> evidence = new ArrayList<>();

    @OneToMany(mappedBy = "task", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id")
    private List<TaskStatusHistory> history = new ArrayList<>();

    @OneToMany(mappedBy = "task", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id")
    private List<OperationRecord> operations = new ArrayList<>();

    @ElementCollection
    @CollectionTable(name = "task_resources", joinColumns = @JoinColumn(name = "task_id"))
    private List<TaskResource> resources = new ArrayList<>();

    protected Task() {
    }

    public Task(Long complaintId, Long cityId, String title, String description, OperationType operationType,
            Priority priority, Double latitude, Double longitude, LocalDateTime deadline, String createdBy) {
        this.complaintId = complaintId;
        this.cityId = cityId;
        this.title = title;
        this.description = description;
        this.operationType = operationType;
        this.priority = priority;
        this.latitude = latitude;
        this.longitude = longitude;
        this.deadline = deadline;
        history.add(new TaskStatusHistory(this, null, status, createdBy, "Task created"));
    }

    public void changeStatus(TaskStatus newStatus, String changedBy, String comment) {
        history.add(new TaskStatusHistory(this, status, newStatus, changedBy, comment));
        this.status = newStatus;
    }

    public void assignTo(Long employeeId, String administratorId) {
        assignments.add(new TaskAssignment(this, employeeId, administratorId));
    }

    public void plan(LocalDateTime newStartDate, LocalDateTime newDeadline, List<TaskResource> newResources) {
        this.startDate = newStartDate;
        this.deadline = newDeadline;
        resources.clear();
        resources.addAll(newResources);
    }

    public void addEvidence(Long employeeId, String fileUrl, EvidenceType type) {
        evidence.add(new TaskEvidence(this, employeeId, fileUrl, type));
    }

    public void addOperation(OperationType type, Double quantity, String unit, String materialsUsed, String notes) {
        operations.add(new OperationRecord(this, type, quantity, unit, materialsUsed, notes));
    }

    /** The assignment that counts today, if any. */
    public Optional<TaskAssignment> currentAssignment() {
        return assignments.stream()
                .filter(assignment -> assignment.getAssignmentStatus() != AssignmentStatus.REASSIGNED)
                .findFirst();
    }

    public Long getId() {
        return id;
    }

    public Long getComplaintId() {
        return complaintId;
    }

    public Long getCityId() {
        return cityId;
    }

    public String getTitle() {
        return title;
    }

    public String getDescription() {
        return description;
    }

    public OperationType getOperationType() {
        return operationType;
    }

    public Priority getPriority() {
        return priority;
    }

    public Double getLatitude() {
        return latitude;
    }

    public Double getLongitude() {
        return longitude;
    }

    public LocalDateTime getStartDate() {
        return startDate;
    }

    public LocalDateTime getDeadline() {
        return deadline;
    }

    public TaskStatus getStatus() {
        return status;
    }

    public List<TaskEvidence> getEvidence() {
        return evidence;
    }

    public List<OperationRecord> getOperations() {
        return operations;
    }

    public List<TaskStatusHistory> getHistory() {
        return history;
    }

    public List<TaskResource> getResources() {
        return resources;
    }
}
