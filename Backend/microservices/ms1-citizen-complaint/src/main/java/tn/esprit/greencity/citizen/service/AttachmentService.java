package tn.esprit.greencity.citizen.service;

import java.net.URI;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.greencity.citizen.dto.AttachmentRequest;
import tn.esprit.greencity.citizen.dto.AttachmentResponse;
import tn.esprit.greencity.citizen.entity.Complaint;
import tn.esprit.greencity.citizen.entity.ComplaintStatus;
import tn.esprit.greencity.citizen.entity.ReportAttachment;
import tn.esprit.greencity.citizen.exception.BadRequestException;
import tn.esprit.greencity.citizen.exception.ConflictException;
import tn.esprit.greencity.citizen.exception.ResourceNotFoundException;
import tn.esprit.greencity.citizen.repository.ComplaintRepository;
import tn.esprit.greencity.citizen.repository.ReportAttachmentRepository;
import tn.esprit.greencity.citizen.security.CurrentUser;

@Service
public class AttachmentService {

    private final ComplaintRepository complaintRepository;
    private final ReportAttachmentRepository attachmentRepository;
    private final CurrentUser currentUser;

    public AttachmentService(
            ComplaintRepository complaintRepository,
            ReportAttachmentRepository attachmentRepository,
            CurrentUser currentUser) {
        this.complaintRepository = complaintRepository;
        this.attachmentRepository = attachmentRepository;
        this.currentUser = currentUser;
    }

    @Transactional
    public AttachmentResponse addAttachment(Long complaintId, AttachmentRequest request) {
        Complaint complaint = getComplaintOrThrow(complaintId);
        currentUser.requireOwner(complaint.getCitizenKeycloakId());
        ensureSubmitted(complaint);
        validateUri(request.fileUrl());

        ReportAttachment attachment = new ReportAttachment(
                complaint,
                request.fileUrl(),
                request.fileType(),
                LocalDateTime.now()
        );
        return AttachmentResponse.from(attachmentRepository.save(attachment));
    }

    @Transactional(readOnly = true)
    public List<AttachmentResponse> listAttachments(Long complaintId) {
        Complaint complaint = getComplaintOrThrow(complaintId);
        currentUser.requireOwnerOrAdminOf(complaint.getCitizenKeycloakId(), complaint.getCity().getId());

        return attachmentRepository.findByComplaintIdOrderByUploadedAtAscIdAsc(complaintId).stream()
                .map(AttachmentResponse::from)
                .toList();
    }

    @Transactional
    public void deleteAttachment(Long complaintId, Long attachmentId) {
        Complaint complaint = getComplaintOrThrow(complaintId);
        currentUser.requireOwner(complaint.getCitizenKeycloakId());
        ensureSubmitted(complaint);

        ReportAttachment attachment = attachmentRepository.findByIdAndComplaintId(attachmentId, complaintId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Attachment not found with id " + attachmentId + " for complaint " + complaintId));

        attachmentRepository.delete(attachment);
    }

    private Complaint getComplaintOrThrow(Long complaintId) {
        return complaintRepository.findById(complaintId)
                .orElseThrow(() -> new ResourceNotFoundException("Complaint not found with id: " + complaintId));
    }

    private void ensureSubmitted(Complaint complaint) {
        if (complaint.getStatus() != ComplaintStatus.SUBMITTED) {
            throw new ConflictException(
                    "Attachments can only be modified while complaint status is SUBMITTED (current: "
                            + complaint.getStatus() + ")");
        }
    }

    private void validateUri(String fileUrl) {
        try {
            URI uri = URI.create(fileUrl);
            if (uri.getScheme() == null || uri.getHost() == null || uri.getHost().isBlank()) {
                throw new BadRequestException("File URL must be a valid http(s) URL");
            }
            if (uri.getPort() > 65535) {
                throw new BadRequestException("File URL has an invalid port");
            }
        } catch (IllegalArgumentException ex) {
            throw new BadRequestException("File URL must be a valid http(s) URL");
        }
    }
}
