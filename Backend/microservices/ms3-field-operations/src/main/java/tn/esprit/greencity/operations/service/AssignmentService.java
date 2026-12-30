package tn.esprit.greencity.operations.service;

import java.time.LocalDateTime;
import java.util.List;
import org.springframework.stereotype.Service;
import tn.esprit.greencity.operations.client.HrClient;
import tn.esprit.greencity.operations.client.HrClient.EmployeeDto;
import tn.esprit.greencity.operations.client.ResourcesClient;
import tn.esprit.greencity.operations.client.ResourcesClient.ReservationDto;
import tn.esprit.greencity.operations.dto.AssignTaskRequest;
import tn.esprit.greencity.operations.dto.PlanResourcesRequest;
import tn.esprit.greencity.operations.dto.ResourceRequest;
import tn.esprit.greencity.operations.dto.TaskDetailResponse;
import tn.esprit.greencity.operations.entity.TaskResource;
import tn.esprit.greencity.operations.entity.TaskStatus;
import tn.esprit.greencity.operations.exception.BadRequestException;
import tn.esprit.greencity.operations.exception.ConflictException;
import tn.esprit.greencity.operations.exception.ServiceUnavailableException;
import tn.esprit.greencity.operations.service.TaskService.Assignable;

/** Asks MS2 and MS4 first, outside any database transaction, then lets TaskService save the result. */
@Service
public class AssignmentService {

    private final TaskService taskService;
    private final HrClient hrClient;
    private final ResourcesClient resourcesClient;

    public AssignmentService(TaskService taskService, HrClient hrClient, ResourcesClient resourcesClient) {
        this.taskService = taskService;
        this.hrClient = hrClient;
        this.resourcesClient = resourcesClient;
    }

    /**
     * MS2 down: refused with 503. A resource already taken: refused with 409.
     * MS4 down: the employee is assigned and the task waits in PENDING_RESOURCES.
     */
    public TaskDetailResponse assign(Long taskId, AssignTaskRequest request) {
        requirePeriod(request.startDate(), request.deadline());
        Assignable task = taskService.requireAssignable(taskId, TaskStatus.PENDING_ASSIGNMENT);

        EmployeeDto employee = hrClient.getEmployee(request.employeeId());
        if (!"ACTIVE".equals(employee.employmentStatus())) {
            throw new ConflictException("This employee is not active: " + employee.employmentStatus());
        }
        if (!task.cityId().equals(employee.cityId())) {
            throw new ConflictException("This employee works for another city");
        }

        List<TaskResource> resources = toEntities(request.resources());
        boolean reserved = true;
        if (!resources.isEmpty() || task.mayHoldResources()) {
            try {
                resourcesClient.reserve(new ReservationDto(taskId, request.startDate(), request.deadline(), resources));
            } catch (ServiceUnavailableException ex) {
                // Nothing to wait for when nothing is needed: old reservations end with the task
                reserved = resources.isEmpty();
            }
        }
        return taskService.saveAssignment(
                taskId, request.employeeId(), request.startDate(), request.deadline(), resources, reserved);
    }

    /** For a task waiting in PENDING_RESOURCES. MS4 still down: 503, and the task keeps waiting. */
    public TaskDetailResponse planResources(Long taskId, PlanResourcesRequest request) {
        requirePeriod(request.startDate(), request.deadline());
        taskService.requireAssignable(taskId, TaskStatus.PENDING_RESOURCES);
        List<TaskResource> resources = toEntities(request.resources());
        try {
            resourcesClient.reserve(new ReservationDto(taskId, request.startDate(), request.deadline(), resources));
        } catch (ServiceUnavailableException ex) {
            if (!resources.isEmpty()) {
                throw ex;
            }
        }
        return taskService.saveResources(taskId, request.startDate(), request.deadline(), resources);
    }

    private static List<TaskResource> toEntities(List<ResourceRequest> requests) {
        return requests.stream().map(ResourceRequest::toEntity).toList();
    }

    private static void requirePeriod(LocalDateTime start, LocalDateTime deadline) {
        if (!deadline.isAfter(start)) {
            throw new BadRequestException("The deadline must be after the start date");
        }
    }
}
