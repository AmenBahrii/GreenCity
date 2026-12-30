package tn.esprit.greencity.operations.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.core.io.Resource;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import tn.esprit.greencity.operations.dto.AssignTaskRequest;
import tn.esprit.greencity.operations.dto.ChangeStatusRequest;
import tn.esprit.greencity.operations.dto.CreateTaskRequest;
import tn.esprit.greencity.operations.dto.OperationRequest;
import tn.esprit.greencity.operations.dto.PlanResourcesRequest;
import tn.esprit.greencity.operations.dto.ReasonRequest;
import tn.esprit.greencity.operations.dto.TaskDetailResponse;
import tn.esprit.greencity.operations.dto.TaskResponse;
import tn.esprit.greencity.operations.dto.VerifyTaskRequest;
import tn.esprit.greencity.operations.dto.WorkloadResponse;
import tn.esprit.greencity.operations.entity.EvidenceType;
import tn.esprit.greencity.operations.entity.TaskStatus;
import tn.esprit.greencity.operations.service.AssignmentService;
import tn.esprit.greencity.operations.service.TaskService;
import tn.esprit.greencity.operations.storage.FileStorage;

@RestController
@RequestMapping("/api/v1/tasks")
@Tag(name = "Tasks")
public class TaskController {

    private final TaskService taskService;
    private final AssignmentService assignmentService;

    public TaskController(TaskService taskService, AssignmentService assignmentService) {
        this.taskService = taskService;
        this.assignmentService = assignmentService;
    }

    @GetMapping
    @Operation(summary = "List tasks: those of the city (ADMIN) or one's own (EMPLOYEE)")
    public Page<TaskResponse> findAll(
            @RequestParam(required = false) Long complaintId,
            @RequestParam(required = false) TaskStatus status,
            @PageableDefault(size = 20, sort = "id", direction = Sort.Direction.DESC) Pageable pageable) {
        return taskService.findAll(complaintId, status, pageable);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get a task with its evidence and history (ADMIN of the city, assigned EMPLOYEE)")
    public TaskDetailResponse findById(@PathVariable Long id) {
        return taskService.findById(id);
    }

    @GetMapping("/workload")
    @Operation(summary = "Unfinished tasks per employee of the city, used by MS5 (ADMIN)")
    public List<WorkloadResponse> findWorkload() {
        return taskService.findWorkload();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Plan a task without a complaint in the administrator's city (ADMIN)")
    public TaskDetailResponse create(@Valid @RequestBody CreateTaskRequest request) {
        return taskService.create(request);
    }

    @PutMapping("/{id}/unassign")
    @Operation(summary = "Take the task back from its employee, to give it to somebody else (ADMIN of the city)")
    public TaskDetailResponse unassign(@PathVariable Long id, @Valid @RequestBody ReasonRequest request) {
        return taskService.unassign(id, request.reason());
    }

    @PutMapping("/{id}/cancel")
    @Operation(summary = "Cancel an unfinished task; its complaint is closed with the reason (ADMIN of the city)")
    public TaskDetailResponse cancel(@PathVariable Long id, @Valid @RequestBody ReasonRequest request) {
        return taskService.cancel(id, request.reason());
    }

    @PostMapping("/{id}/operations")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Record work done, with its quantity (assigned EMPLOYEE, while in progress)")
    public TaskDetailResponse addOperation(@PathVariable Long id, @Valid @RequestBody OperationRequest request) {
        return taskService.addOperation(id, request);
    }

    @PostMapping("/{id}/assign")
    @Operation(summary = "Assign an employee and reserve resources (ADMIN of the city)",
            description = "503 if MS2 is down; 409 if a resource is taken; if MS4 is down the task waits in PENDING_RESOURCES.")
    public TaskDetailResponse assign(@PathVariable Long id, @Valid @RequestBody AssignTaskRequest request) {
        return assignmentService.assign(id, request);
    }

    @PutMapping("/{id}/resources")
    @Operation(summary = "Reserve the resources of a task in PENDING_RESOURCES (ADMIN of the city)")
    public TaskDetailResponse planResources(@PathVariable Long id, @Valid @RequestBody PlanResourcesRequest request) {
        return assignmentService.planResources(id, request);
    }

    @PatchMapping("/{id}/status")
    @Operation(summary = "Start (IN_PROGRESS) or submit (PENDING_VERIFICATION) the work (assigned EMPLOYEE)")
    public TaskDetailResponse changeStatus(@PathVariable Long id, @Valid @RequestBody ChangeStatusRequest request) {
        return taskService.changeStatus(id, request.status());
    }

    @PostMapping(path = "/{id}/evidence", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Upload a photo or document of the work (assigned EMPLOYEE)")
    public TaskDetailResponse addEvidence(
            @PathVariable Long id, @RequestParam EvidenceType evidenceType, @RequestPart MultipartFile file) {
        return taskService.addEvidence(id, evidenceType, file);
    }

    @GetMapping("/{id}/files/{name}")
    @Operation(summary = "Get an uploaded file (ADMIN of the city, assigned EMPLOYEE)")
    public ResponseEntity<Resource> loadFile(@PathVariable Long id, @PathVariable String name) {
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(FileStorage.contentTypeOf(name)))
                .body(taskService.loadFile(id, name));
    }

    @PutMapping("/{id}/verify")
    @Operation(summary = "Approve the work or send it back with a comment (ADMIN of the city)")
    public TaskDetailResponse verify(@PathVariable Long id, @Valid @RequestBody VerifyTaskRequest request) {
        return taskService.verify(id, request);
    }
}
