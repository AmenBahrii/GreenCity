package tn.esprit.greencity.operations.dto;

import java.time.LocalDateTime;
import java.util.List;
import tn.esprit.greencity.operations.entity.AssignmentStatus;
import tn.esprit.greencity.operations.entity.EvidenceType;
import tn.esprit.greencity.operations.entity.OperationType;
import tn.esprit.greencity.operations.entity.Priority;
import tn.esprit.greencity.operations.entity.Task;
import tn.esprit.greencity.operations.entity.TaskResource;
import tn.esprit.greencity.operations.entity.TaskStatus;

public record TaskDetailResponse(
        Long id, Long complaintId, Long cityId, String title, String description, OperationType operationType,
        Priority priority, Double latitude, Double longitude, LocalDateTime startDate, LocalDateTime deadline,
        TaskStatus status, Assignment assignment, List<TaskResource> resources, List<Evidence> evidence,
        List<Work> operations, List<History> history) {

    public record Assignment(Long employeeId, String assignedBy, LocalDateTime assignedAt, AssignmentStatus status) {
    }

    public record Evidence(Long id, Long employeeId, String fileUrl, EvidenceType evidenceType, LocalDateTime uploadedAt) {
    }

    public record Work(Long id, OperationType operationType, LocalDateTime performedAt, Double quantity, String unit,
            String materialsUsed, String notes) {
    }

    public record History(TaskStatus oldStatus, TaskStatus newStatus, String changedBy, String comment, LocalDateTime changedAt) {
    }

    public static TaskDetailResponse from(Task task) {
        return new TaskDetailResponse(task.getId(), task.getComplaintId(), task.getCityId(), task.getTitle(),
                task.getDescription(), task.getOperationType(), task.getPriority(), task.getLatitude(),
                task.getLongitude(), task.getStartDate(), task.getDeadline(), task.getStatus(),
                task.currentAssignment()
                        .map(a -> new Assignment(a.getEmployeeId(), a.getAssignedBy(), a.getAssignedAt(), a.getAssignmentStatus()))
                        .orElse(null),
                List.copyOf(task.getResources()),
                task.getEvidence().stream()
                        .map(e -> new Evidence(e.getId(), e.getEmployeeId(), e.getFileUrl(), e.getEvidenceType(), e.getUploadedAt()))
                        .toList(),
                task.getOperations().stream()
                        .map(o -> new Work(o.getId(), o.getOperationType(), o.getPerformedAt(), o.getQuantity(), o.getUnit(),
                                o.getMaterialsUsed(), o.getNotes()))
                        .toList(),
                task.getHistory().stream()
                        .map(h -> new History(h.getOldStatus(), h.getNewStatus(), h.getChangedBy(), h.getComment(), h.getChangedAt()))
                        .toList());
    }
}
