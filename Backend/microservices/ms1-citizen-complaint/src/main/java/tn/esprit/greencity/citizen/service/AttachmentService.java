package tn.esprit.greencity.citizen.service;

import java.time.LocalDateTime;
import java.util.List;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import tn.esprit.greencity.citizen.dto.AttachmentResponse;
import tn.esprit.greencity.citizen.entity.Complaint;
import tn.esprit.greencity.citizen.entity.ComplaintStatus;
import tn.esprit.greencity.citizen.entity.ReportAttachment;
import tn.esprit.greencity.citizen.exception.ConflictException;
import tn.esprit.greencity.citizen.exception.ResourceNotFoundException;
import tn.esprit.greencity.citizen.repository.ComplaintRepository;
import tn.esprit.greencity.citizen.repository.ReportAttachmentRepository;
import tn.esprit.greencity.citizen.security.CurrentUser;
import tn.esprit.greencity.citizen.storage.FileStorage;

@Service
public class AttachmentService {

    private final ComplaintRepository complaintRepository;
    private final ReportAttachmentRepository attachmentRepository;
    private final FileStorage fileStorage;
    private final CurrentUser currentUser;

    public AttachmentService(
            ComplaintRepository complaintRepository,
            ReportAttachmentRepository attachmentRepository,
            FileStorage fileStorage,
            CurrentUser currentUser) {
        this.complaintRepository = complaintRepository;
        this.attachmentRepository = attachmentRepository;
        this.fileStorage = fileStorage;
        this.currentUser = currentUser;
    }

    @Transactional
    public AttachmentResponse addAttachment(Long complaintId, MultipartFile file) {
        Complaint complaint = getComplaintOrThrow(complaintId);
        currentUser.requireOwner(complaint.getCitizenKeycloakId());
        ensureSubmitted(complaint);

        FileStorage.StoredFile stored = fileStorage.store(file);
        ReportAttachment attachment = new ReportAttachment(
                complaint, fileUrl(complaintId, stored.name()), stored.contentType(), LocalDateTime.now());
        return AttachmentResponse.from(attachmentRepository.save(attachment));
    }

    @Transactional(readOnly = true)
    public Resource loadFile(Long complaintId, String name) {
        Complaint complaint = getComplaintOrThrow(complaintId);
        currentUser.requireOwnerOrAdminOf(complaint.getCitizenKeycloakId(), complaint.getCity().getId());
        String url = fileUrl(complaintId, name);
        if (complaint.getAttachments().stream().noneMatch(attachment -> attachment.getFileUrl().equals(url))) {
            throw new ResourceNotFoundException("File not found: " + name);
        }
        return fileStorage.load(name);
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
        attachmentRepository.flush();
        fileStorage.delete(attachment.fileName());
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

    private static String fileUrl(Long complaintId, String name) {
        return "/api/v1/complaints/" + complaintId + "/attachments/files/" + name;
    }
}
