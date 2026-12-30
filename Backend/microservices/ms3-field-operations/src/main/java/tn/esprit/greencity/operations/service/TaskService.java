package tn.esprit.greencity.operations.service;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.core.io.Resource;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import tn.esprit.greencity.operations.dto.CreateTaskRequest;
import tn.esprit.greencity.operations.dto.OperationRequest;
import tn.esprit.greencity.operations.dto.TaskDetailResponse;
import tn.esprit.greencity.operations.dto.TaskResponse;
import tn.esprit.greencity.operations.dto.VerifyTaskRequest;
import tn.esprit.greencity.operations.dto.WorkloadResponse;
import tn.esprit.greencity.operations.entity.AssignmentStatus;
import tn.esprit.greencity.operations.entity.EvidenceType;
import tn.esprit.greencity.operations.entity.OperationType;
import tn.esprit.greencity.operations.entity.Priority;
import tn.esprit.greencity.operations.entity.Task;
import tn.esprit.greencity.operations.entity.TaskAssignment;
import tn.esprit.greencity.operations.entity.TaskResource;
import tn.esprit.greencity.operations.entity.TaskStatus;
import tn.esprit.greencity.operations.exception.BadRequestException;
import tn.esprit.greencity.operations.exception.ConflictException;
import tn.esprit.greencity.operations.exception.ForbiddenException;
import tn.esprit.greencity.operations.exception.ResourceNotFoundException;
import tn.esprit.greencity.operations.messaging.Outbox;
import tn.esprit.greencity.operations.repository.TaskRepository;
import tn.esprit.greencity.operations.security.CurrentUser;
import tn.esprit.greencity.operations.security.CurrentUser.Identity;
import tn.esprit.greencity.operations.security.CurrentUser.Role;
import tn.esprit.greencity.operations.storage.FileStorage;

@Service
public class TaskService {

    private static final String SYSTEM = "system";
    private static final int DUE_SOON_DAYS = 2;
    private static final Set<TaskStatus> UNFINISHED = Set.of(TaskStatus.ASSIGNED, TaskStatus.PENDING_RESOURCES,
            TaskStatus.IN_PROGRESS, TaskStatus.PENDING_VERIFICATION);
    private static final Set<TaskStatus> REASSIGNABLE = Set.of(TaskStatus.ASSIGNED, TaskStatus.PENDING_RESOURCES,
            TaskStatus.IN_PROGRESS);

    private final TaskRepository tasks;
    private final EmployeeIdentity employeeIdentity;
    private final FileStorage fileStorage;
    private final Outbox outbox;
    private final CurrentUser currentUser;

    public TaskService(
            TaskRepository tasks,
            EmployeeIdentity employeeIdentity,
            FileStorage fileStorage,
            Outbox outbox,
            CurrentUser currentUser) {
        this.tasks = tasks;
        this.employeeIdentity = employeeIdentity;
        this.fileStorage = fileStorage;
        this.outbox = outbox;
        this.currentUser = currentUser;
    }

    // ---------- Reading ----------

    /** An administrator sees the tasks of their city, an employee their own. */
    @Transactional(readOnly = true)
    public Page<TaskResponse> findAll(Long complaintId, TaskStatus status, Pageable pageable) {
        Identity user = currentUser.requireRole(Role.ADMIN, Role.EMPLOYEE);
        Page<Task> page = user.isAdmin()
                ? tasks.findInCity(user.requireCity(), complaintId, status, pageable)
                : tasks.findOfEmployee(employeeIdentity.requireEmployeeId(), status, pageable);
        return page.map(TaskResponse::from);
    }

    @Transactional(readOnly = true)
    public TaskDetailResponse findById(Long id) {
        return TaskDetailResponse.from(getVisible(id));
    }

    @Transactional(readOnly = true)
    public List<WorkloadResponse> findWorkload() {
        Long cityId = currentUser.requireRole(Role.ADMIN).requireCity();
        LocalDateTime soon = LocalDateTime.now().plusDays(DUE_SOON_DAYS);
        return tasks.findAssignmentsInCity(cityId, UNFINISHED).stream()
                .collect(Collectors.groupingBy(TaskAssignment::getEmployeeId))
                .entrySet().stream()
                .map(entry -> new WorkloadResponse(entry.getKey(), entry.getValue().size(),
                        (int) entry.getValue().stream()
                                .filter(assignment -> assignment.getTask().getDeadline().isBefore(soon))
                                .count()))
                .toList();
    }

    @Transactional(readOnly = true)
    public Resource loadFile(Long id, String name) {
        String url = fileUrl(id, name);
        if (getVisible(id).getEvidence().stream().noneMatch(evidence -> evidence.getFileUrl().equals(url))) {
            throw new ResourceNotFoundException("File not found: " + name);
        }
        return fileStorage.load(name);
    }

    // ---------- Events from other services ----------

    @Transactional
    public void createFromComplaint(Long complaintId, Long cityId, String title, String description,
            String category, Priority priority, Double latitude, Double longitude, String validatedBy) {
        if (tasks.existsByComplaintId(complaintId)) {
            return;
        }
        LocalDateTime deadline = LocalDateTime.now().plusDays(switch (priority) {
            case CRITICAL -> 1;
            case HIGH -> 3;
            case MEDIUM -> 7;
            case LOW -> 14;
        });
        tasks.save(new Task(complaintId, cityId, title, description, OperationType.forCategory(category),
                priority, latitude, longitude, deadline, validatedBy));
    }

    /** Work the city decides itself, such as emptying a bin before anybody complains. */
    @Transactional
    public TaskDetailResponse create(CreateTaskRequest request) {
        Identity admin = currentUser.requireRole(Role.ADMIN);
        return TaskDetailResponse.from(tasks.saveAndFlush(new Task(null, admin.requireCity(), request.title().trim(),
                request.description().trim(), request.operationType(), request.priority(), request.latitude(),
                request.longitude(), request.deadline(), admin.userId())));
    }

    /** MS4 did reserve, although its answer never reached us: the waiting task can go on. */
    @Transactional
    public void confirmResources(Long taskId, List<TaskResource> reserved) {
        tasks.findById(taskId)
                .filter(task -> task.getStatus() == TaskStatus.PENDING_RESOURCES)
                .filter(task -> new HashSet<>(task.getResources()).equals(new HashSet<>(reserved)))
                .ifPresent(task -> task.changeStatus(TaskStatus.ASSIGNED, SYSTEM, "Resources reserved"));
    }

    // ---------- Assignment, saved after AssignmentService has asked MS2 and MS4 ----------

    @Transactional(readOnly = true)
    public Assignable requireAssignable(Long id, TaskStatus expected) {
        Task task = getOfMyCity(id);
        requireStatus(task, expected);
        return new Assignable(task.getCityId(), !task.getResources().isEmpty());
    }

    /** "mayHoldResources": a former assignment chose some, so MS4 may still keep them reserved. */
    public record Assignable(Long cityId, boolean mayHoldResources) {
    }

    @Transactional
    public TaskDetailResponse saveAssignment(Long id, Long employeeId, LocalDateTime startDate, LocalDateTime deadline,
            List<TaskResource> resources, boolean reserved) {
        Task task = getOfMyCity(id);
        requireStatus(task, TaskStatus.PENDING_ASSIGNMENT);
        String administratorId = currentUser.requireIdentity().userId();
        task.assignTo(employeeId, administratorId);
        task.plan(startDate, deadline, resources);
        task.changeStatus(reserved ? TaskStatus.ASSIGNED : TaskStatus.PENDING_RESOURCES, administratorId,
                reserved ? "Employee assigned" : "Employee assigned; resources could not be reserved yet");
        publish("task.assigned", "TaskAssigned", task, administratorId, Map.of());
        return save(task);
    }

    @Transactional
    public TaskDetailResponse saveResources(Long id, LocalDateTime startDate, LocalDateTime deadline,
            List<TaskResource> resources) {
        Task task = getOfMyCity(id);
        requireStatus(task, TaskStatus.PENDING_RESOURCES);
        task.plan(startDate, deadline, resources);
        task.changeStatus(TaskStatus.ASSIGNED, currentUser.requireIdentity().userId(),
                resources.isEmpty() ? "Continues without resources" : "Resources reserved");
        return save(task);
    }

    // ---------- The employee's work ----------

    /** The employee starts the work, then submits it once an "after" photo proves it. */
    @Transactional
    public TaskDetailResponse changeStatus(Long id, TaskStatus newStatus) {
        Task task = getAssignedToMe(id);
        String userId = currentUser.requireIdentity().userId();
        switch (newStatus) {
            case IN_PROGRESS -> {
                requireStatus(task, TaskStatus.ASSIGNED);
                task.changeStatus(newStatus, userId, "Work started");
                task.currentAssignment().orElseThrow().setAssignmentStatus(AssignmentStatus.ACCEPTED);
                publish("task.started", "TaskStarted", task, userId, Map.of());
            }
            case PENDING_VERIFICATION -> {
                requireStatus(task, TaskStatus.IN_PROGRESS);
                if (task.getEvidence().stream().noneMatch(e -> e.getEvidenceType() == EvidenceType.AFTER_PHOTO)) {
                    throw new ConflictException("Add a photo of the finished work first");
                }
                task.changeStatus(newStatus, userId, "Work submitted");
            }
            default -> throw new BadRequestException("An employee can only start or submit a task");
        }
        return save(task);
    }

    @Transactional
    public TaskDetailResponse addEvidence(Long id, EvidenceType type, MultipartFile file) {
        Task task = getAssignedToMe(id);
        requireStatus(task, TaskStatus.IN_PROGRESS);
        FileStorage.StoredFile stored = fileStorage.store(file);
        task.addEvidence(employeeIdentity.requireEmployeeId(), fileUrl(id, stored.name()), type);
        return save(task);
    }

    @Transactional
    public TaskDetailResponse addOperation(Long id, OperationRequest request) {
        Task task = getAssignedToMe(id);
        requireStatus(task, TaskStatus.IN_PROGRESS);
        task.addOperation(request.operationType(), request.quantity(), request.unit().trim(),
                request.materialsUsed(), request.notes());
        return save(task);
    }

    // ---------- The administrator's decision ----------

    /** The reserved resources stay with the task, ready for the next employee. */
    @Transactional
    public TaskDetailResponse unassign(Long id, String reason) {
        Task task = getOfMyCity(id);
        if (!REASSIGNABLE.contains(task.getStatus())) {
            throw new ConflictException("This task cannot change hands (current: " + task.getStatus() + ")");
        }
        task.currentAssignment().orElseThrow().setAssignmentStatus(AssignmentStatus.REASSIGNED);
        task.changeStatus(TaskStatus.PENDING_ASSIGNMENT, currentUser.requireIdentity().userId(), reason.trim());
        return save(task);
    }

    /** MS4 then releases the resources and MS1 tells the citizen. */
    @Transactional
    public TaskDetailResponse cancel(Long id, String reason) {
        Task task = getOfMyCity(id);
        if (task.getStatus() == TaskStatus.COMPLETED || task.getStatus() == TaskStatus.CANCELLED) {
            throw new ConflictException("This task is already " + task.getStatus());
        }
        String administratorId = currentUser.requireIdentity().userId();
        task.changeStatus(TaskStatus.CANCELLED, administratorId, reason.trim());
        publish("task.cancelled", "TaskCancelled", task, administratorId, Map.of("reason", reason.trim()));
        return save(task);
    }

    @Transactional
    public TaskDetailResponse verify(Long id, VerifyTaskRequest request) {
        Task task = getOfMyCity(id);
        requireStatus(task, TaskStatus.PENDING_VERIFICATION);
        String administratorId = currentUser.requireIdentity().userId();
        String comment = request.comment() == null || request.comment().isBlank() ? null : request.comment().trim();
        if (request.approved()) {
            task.changeStatus(TaskStatus.COMPLETED, administratorId, comment != null ? comment : "Work verified");
            task.currentAssignment().orElseThrow().setAssignmentStatus(AssignmentStatus.COMPLETED);
            publish("task.completed", "TaskCompleted", task, administratorId, Map.of(
                    "onTime", !LocalDateTime.now().isAfter(task.getDeadline()),
                    // For the indicators of MS4
                    "operations", task.getOperations().stream()
                            .map(o -> Map.of("operationType", o.getOperationType(), "quantity", o.getQuantity(), "unit", o.getUnit()))
                            .toList()));
        } else {
            if (comment == null) {
                throw new BadRequestException("Say what is missing when you send the work back");
            }
            task.changeStatus(TaskStatus.IN_PROGRESS, administratorId, comment);
        }
        return save(task);
    }

    // ---------- Helpers ----------

    /** Written now, so the answer contains the ids of new rows. */
    private TaskDetailResponse save(Task task) {
        tasks.flush();
        return TaskDetailResponse.from(task);
    }

    private void publish(String routingKey, String eventType, Task task, String changedBy,
            Map<String, Object> more) {
        Map<String, Object> payload = new HashMap<>(more);
        payload.put("taskId", task.getId());
        // Null for a task the city planned itself
        payload.put("complaintId", task.getComplaintId());
        payload.put("cityId", task.getCityId());
        payload.put("employeeId", task.currentAssignment().map(TaskAssignment::getEmployeeId).orElse(null));
        payload.put("changedBy", changedBy);
        outbox.add(routingKey, eventType, payload);
    }

    private Task getVisible(Long id) {
        return currentUser.requireRole(Role.ADMIN, Role.EMPLOYEE).isAdmin() ? getOfMyCity(id) : getAssignedToMe(id);
    }

    private Task getOfMyCity(Long id) {
        currentUser.requireRole(Role.ADMIN);
        Task task = get(id);
        currentUser.requireAdminOf(task.getCityId());
        return task;
    }

    private Task getAssignedToMe(Long id) {
        Long employeeId = employeeIdentity.requireEmployeeId();
        Task task = get(id);
        if (task.currentAssignment().filter(a -> a.getEmployeeId().equals(employeeId)).isEmpty()) {
            throw new ForbiddenException("Access denied: this task is not assigned to you");
        }
        return task;
    }

    private Task get(Long id) {
        return tasks.findById(id).orElseThrow(() -> new ResourceNotFoundException("Task not found with id: " + id));
    }

    private static void requireStatus(Task task, TaskStatus expected) {
        if (task.getStatus() != expected) {
            throw new ConflictException("The task must be " + expected + " for this (current: " + task.getStatus() + ")");
        }
    }

    private static String fileUrl(Long id, String name) {
        return "/api/v1/tasks/" + id + "/files/" + name;
    }
}
