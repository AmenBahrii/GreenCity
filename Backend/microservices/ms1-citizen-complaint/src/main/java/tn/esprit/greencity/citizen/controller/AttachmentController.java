package tn.esprit.greencity.citizen.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import tn.esprit.greencity.citizen.dto.AttachmentRequest;
import tn.esprit.greencity.citizen.dto.AttachmentResponse;
import tn.esprit.greencity.citizen.service.AttachmentService;

@RestController
@RequestMapping("/api/v1/complaints/{id}/attachments")
@Tag(name = "Attachments", description = "Complaint attachment metadata endpoints")
public class AttachmentController {

    private final AttachmentService attachmentService;

    public AttachmentController(AttachmentService attachmentService) {
        this.attachmentService = attachmentService;
    }

    @PostMapping
    @Operation(summary = "Add attachment metadata to a complaint (owner only, while SUBMITTED)")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Attachment added"),
            @ApiResponse(responseCode = "400", description = "Validation error (invalid URL or file type)"),
            @ApiResponse(responseCode = "401", description = "Missing or invalid access token"),
            @ApiResponse(responseCode = "403", description = "Only the owner can add attachments"),
            @ApiResponse(responseCode = "404", description = "Complaint not found"),
            @ApiResponse(responseCode = "409", description = "Complaint is not in SUBMITTED status")
    })
    public ResponseEntity<AttachmentResponse> addAttachment(
            @PathVariable Long id,
            @Valid @RequestBody AttachmentRequest request) {
        AttachmentResponse created = attachmentService.addAttachment(id, request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{attachmentId}")
                .buildAndExpand(created.id())
                .toUri();
        return ResponseEntity.created(location).body(created);
    }

    @GetMapping
    @Operation(summary = "List attachments of a complaint (owner or ADMIN of the city)")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Attachments retrieved"),
            @ApiResponse(responseCode = "401", description = "Missing or invalid access token"),
            @ApiResponse(responseCode = "403", description = "Neither the owner nor an ADMIN of the city"),
            @ApiResponse(responseCode = "404", description = "Complaint not found")
    })
    public ResponseEntity<List<AttachmentResponse>> listAttachments(@PathVariable Long id) {
        return ResponseEntity.ok(attachmentService.listAttachments(id));
    }

    @DeleteMapping("/{attachmentId}")
    @Operation(summary = "Delete an attachment (owner only, while SUBMITTED)")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Attachment deleted"),
            @ApiResponse(responseCode = "401", description = "Missing or invalid access token"),
            @ApiResponse(responseCode = "403", description = "Only the owner can delete attachments"),
            @ApiResponse(responseCode = "404", description = "Complaint or attachment not found"),
            @ApiResponse(responseCode = "409", description = "Complaint is not in SUBMITTED status")
    })
    public ResponseEntity<Void> deleteAttachment(
            @PathVariable Long id,
            @PathVariable Long attachmentId) {
        attachmentService.deleteAttachment(id, attachmentId);
        return ResponseEntity.noContent().build();
    }
}
