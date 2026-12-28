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
    public Long requireCityOfAssignable(Long id, TaskStatus expected) {
        Task task = getOfMyCity(id);
        requireStatus(task, expected);
        return task.getCityId();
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
        publish("task.assigned", "TaskAssigned", task, administratorId);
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
                publish("task.started", "TaskStarted", task, userId);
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

    // ---------- The administrator's decision ----------

    @Transactional
    public TaskDetailResponse verify(Long id, VerifyTaskRequest request) {
        Task task = getOfMyCity(id);
        requireStatus(task, TaskStatus.PENDING_VERIFICATION);
        String administratorId = currentUser.requireIdentity().userId();
        String comment = request.comment() == null || request.comment().isBlank() ? null : request.comment().trim();
        if (request.approved()) {
            task.changeStatus(TaskStatus.COMPLETED, administratorId, comment != null ? comment : "Work verified");
            task.currentAssignment().orElseThrow().setAssignmentStatus(AssignmentStatus.COMPLETED);
            publish("task.completed", "TaskCompleted", task, administratorId);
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

    private void publish(String routingKey, String eventType, Task task, String changedBy) {
        Map<String, Object> payload = new HashMap<>();
        payload.put("taskId", task.getId());
        payload.put("complaintId", task.getComplaintId());
        payload.put("employeeId", task.currentAssignment().map(TaskAssignment::getEmployeeId).orElse(null));
        payload.put("changedBy", changedBy);
        if (task.getStatus() == TaskStatus.COMPLETED) {
            payload.put("onTime", !LocalDateTime.now().isAfter(task.getDeadline()));
        }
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
