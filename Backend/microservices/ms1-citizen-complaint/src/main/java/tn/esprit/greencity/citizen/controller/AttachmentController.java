package tn.esprit.greencity.citizen.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.net.URI;
import java.util.List;
import org.springframework.core.io.Resource;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import tn.esprit.greencity.citizen.dto.AttachmentResponse;
import tn.esprit.greencity.citizen.service.AttachmentService;
import tn.esprit.greencity.citizen.storage.FileStorage;

@RestController
@RequestMapping("/api/v1/complaints/{id}/attachments")
@Tag(name = "Attachments", description = "Photos and documents of a complaint")
public class AttachmentController {

    private final AttachmentService attachmentService;

    public AttachmentController(AttachmentService attachmentService) {
        this.attachmentService = attachmentService;
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Upload a JPEG, PNG or PDF of at most 5 MB (owner only, while SUBMITTED)")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Attachment added"),
            @ApiResponse(responseCode = "400", description = "Not a JPEG, PNG or PDF file"),
            @ApiResponse(responseCode = "401", description = "Missing or invalid access token"),
            @ApiResponse(responseCode = "403", description = "Only the owner can add attachments"),
            @ApiResponse(responseCode = "404", description = "Complaint not found"),
            @ApiResponse(responseCode = "409", description = "Complaint is not in SUBMITTED status")
    })
    public ResponseEntity<AttachmentResponse> addAttachment(
            @PathVariable Long id,
            @RequestPart MultipartFile file) {
        AttachmentResponse created = attachmentService.addAttachment(id, file);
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

    @GetMapping("/files/{name}")
    @Operation(summary = "Get an uploaded file (owner or ADMIN of the city)")
    public ResponseEntity<Resource> loadFile(@PathVariable Long id, @PathVariable String name) {
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(FileStorage.contentTypeOf(name)))
                .body(attachmentService.loadFile(id, name));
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
