package tn.esprit.greencity.citizen.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import tn.esprit.greencity.citizen.dto.ComplaintDetailResponse;
import tn.esprit.greencity.citizen.dto.ComplaintResponse;
import tn.esprit.greencity.citizen.dto.CreateComplaintRequest;
import tn.esprit.greencity.citizen.dto.RejectComplaintRequest;
import tn.esprit.greencity.citizen.dto.UpdateComplaintRequest;
import tn.esprit.greencity.citizen.dto.ValidateComplaintRequest;
import tn.esprit.greencity.citizen.dto.ValidatedComplaintResponse;
import tn.esprit.greencity.citizen.entity.ComplaintStatus;
import tn.esprit.greencity.citizen.service.ComplaintService;
import tn.esprit.greencity.citizen.service.ValidationService;

@RestController
@RequestMapping("/api/v1/complaints")
@Tag(name = "Complaints", description = "Environmental complaint CRUD endpoints")
public class ComplaintController {

    private final ComplaintService complaintService;
    private final ValidationService validationService;

    public ComplaintController(ComplaintService complaintService, ValidationService validationService) {
        this.complaintService = complaintService;
        this.validationService = validationService;
    }

    @PostMapping
    @Operation(
            summary = "Submit a complaint (CITIZEN)",
            description = "Copies the city from the citizen's profile, sets status SUBMITTED, defaults priority to MEDIUM, and writes an initial history row.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Complaint created"),
            @ApiResponse(responseCode = "400", description = "Validation error"),
            @ApiResponse(responseCode = "401", description = "Missing or invalid access token"),
            @ApiResponse(responseCode = "403", description = "CITIZEN role required"),
            @ApiResponse(responseCode = "409", description = "Missing citizen profile or inactive home city")
    })
    public ResponseEntity<ComplaintResponse> create(@Valid @RequestBody CreateComplaintRequest request) {
        ComplaintResponse created = complaintService.create(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(created.id())
                .toUri();
        return ResponseEntity.created(location).body(created);
    }

    @GetMapping
    @Operation(
            summary = "List complaints (paginated)",
            description = "ADMIN sees the complaints of their own city and can filter by status. CITIZEN always sees only their own complaints.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Complaints page retrieved"),
            @ApiResponse(responseCode = "400", description = "Invalid filter parameter"),
            @ApiResponse(responseCode = "401", description = "Missing or invalid access token"),
            @ApiResponse(responseCode = "403", description = "Invalid role")
    })
    public ResponseEntity<Page<ComplaintResponse>> findAll(
            @RequestParam(required = false) Long cityId,
            @RequestParam(required = false) ComplaintStatus status,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return ResponseEntity.ok(complaintService.findAll(cityId, status, pageable));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get complaint details with status history (owner or ADMIN of the city)")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Complaint found"),
            @ApiResponse(responseCode = "401", description = "Missing or invalid access token"),
            @ApiResponse(responseCode = "403", description = "Neither the owner nor an ADMIN of the city"),
            @ApiResponse(responseCode = "404", description = "Complaint not found")
    })
    public ResponseEntity<ComplaintDetailResponse> findById(@PathVariable Long id) {
        return ResponseEntity.ok(complaintService.findById(id));
    }

    @PutMapping("/{id}")
    @Operation(
            summary = "Update a complaint (owner only, while SUBMITTED)",
            description = "Only category, title, description, latitude, longitude, and priority can be updated.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Complaint updated"),
            @ApiResponse(responseCode = "400", description = "Validation error"),
            @ApiResponse(responseCode = "401", description = "Missing or invalid access token"),
            @ApiResponse(responseCode = "403", description = "Only the owner can update"),
            @ApiResponse(responseCode = "404", description = "Complaint not found"),
            @ApiResponse(responseCode = "409", description = "Complaint is not in SUBMITTED status")
    })
    public ResponseEntity<ComplaintResponse> update(
            @PathVariable Long id,
            @Valid @RequestBody UpdateComplaintRequest request) {
        return ResponseEntity.ok(complaintService.update(id, request));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete a complaint (owner only, while SUBMITTED)", description = "Hard-deletes the complaint and its status history.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Complaint deleted"),
            @ApiResponse(responseCode = "401", description = "Missing or invalid access token"),
            @ApiResponse(responseCode = "403", description = "Only the owner can delete"),
            @ApiResponse(responseCode = "404", description = "Complaint not found"),
            @ApiResponse(responseCode = "409", description = "Complaint is not in SUBMITTED status")
    })
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        complaintService.delete(id);
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/{id}/review")
    @Operation(
            summary = "Start the review of a complaint (ADMIN of the city)",
            description = "Allowed only from SUBMITTED. Optional: a complaint can also be validated or rejected directly.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Complaint under review"),
            @ApiResponse(responseCode = "401", description = "Missing or invalid access token"),
            @ApiResponse(responseCode = "403", description = "ADMIN role required"),
            @ApiResponse(responseCode = "404", description = "Complaint not found"),
            @ApiResponse(responseCode = "409", description = "Complaint status is not SUBMITTED")
    })
    public ResponseEntity<ComplaintDetailResponse> startReview(@PathVariable Long id) {
        return ResponseEntity.ok(complaintService.startReview(id));
    }

    @PutMapping("/{id}/validate")
    @Operation(
            summary = "Validate a complaint (ADMIN of the city)",
            description = "Allowed only from SUBMITTED or UNDER_REVIEW. Optionally overrides priority, sets validatedBy/validatedAt, and records a history row. Announces ComplaintValidated and returns the employees MS5 recommends; if MS5 is down, recommendationFallback is true.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Complaint validated"),
            @ApiResponse(responseCode = "400", description = "Invalid priority value"),
            @ApiResponse(responseCode = "401", description = "Missing or invalid access token"),
            @ApiResponse(responseCode = "403", description = "ADMIN role required"),
            @ApiResponse(responseCode = "404", description = "Complaint not found"),
            @ApiResponse(responseCode = "409", description = "Complaint status is not SUBMITTED or UNDER_REVIEW")
    })
    public ResponseEntity<ValidatedComplaintResponse> validate(
            @PathVariable Long id,
            @Valid @RequestBody(required = false) ValidateComplaintRequest request) {
        return ResponseEntity.ok(validationService.validate(id, request));
    }

    @PutMapping("/{id}/reject")
    @Operation(
            summary = "Reject a complaint (ADMIN of the city)",
            description = "Allowed only from SUBMITTED or UNDER_REVIEW. Requires a rejection reason which is stored in the history row comment.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Complaint rejected"),
            @ApiResponse(responseCode = "400", description = "Missing or invalid rejection reason"),
            @ApiResponse(responseCode = "401", description = "Missing or invalid access token"),
            @ApiResponse(responseCode = "403", description = "ADMIN role required"),
            @ApiResponse(responseCode = "404", description = "Complaint not found"),
            @ApiResponse(responseCode = "409", description = "Complaint status is not SUBMITTED or UNDER_REVIEW")
    })
    public ResponseEntity<ComplaintDetailResponse> reject(
            @PathVariable Long id,
            @Valid @RequestBody RejectComplaintRequest request) {
        return ResponseEntity.ok(complaintService.reject(id, request));
    }
}
