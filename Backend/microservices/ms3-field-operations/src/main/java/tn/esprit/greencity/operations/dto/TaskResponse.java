package tn.esprit.greencity.operations.dto;

import java.time.LocalDateTime;
import tn.esprit.greencity.operations.entity.OperationType;
import tn.esprit.greencity.operations.entity.Priority;
import tn.esprit.greencity.operations.entity.Task;
import tn.esprit.greencity.operations.entity.TaskAssignment;
import tn.esprit.greencity.operations.entity.TaskStatus;

public record TaskResponse(
        Long id, Long complaintId, Long cityId, String title, OperationType operationType, Priority priority,
        LocalDateTime startDate, LocalDateTime deadline, TaskStatus status, Long employeeId) {

    public static TaskResponse from(Task task) {
        return new TaskResponse(task.getId(), task.getComplaintId(), task.getCityId(), task.getTitle(),
                task.getOperationType(), task.getPriority(), task.getStartDate(), task.getDeadline(),
                task.getStatus(), task.currentAssignment().map(TaskAssignment::getEmployeeId).orElse(null));
    }
}
