package tn.esprit.greencity.citizen.service;

import jakarta.persistence.criteria.Predicate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.greencity.citizen.dto.ComplaintDetailResponse;
import tn.esprit.greencity.citizen.dto.ComplaintResponse;
import tn.esprit.greencity.citizen.dto.CreateComplaintRequest;
import tn.esprit.greencity.citizen.dto.RejectComplaintRequest;
import tn.esprit.greencity.citizen.dto.UpdateComplaintRequest;
import tn.esprit.greencity.citizen.dto.ValidateComplaintRequest;
import tn.esprit.greencity.citizen.entity.CitizenProfile;
import tn.esprit.greencity.citizen.entity.City;
import tn.esprit.greencity.citizen.entity.Complaint;
import tn.esprit.greencity.citizen.entity.ComplaintStatus;
import tn.esprit.greencity.citizen.entity.Priority;
import tn.esprit.greencity.citizen.entity.ReportAttachment;
import tn.esprit.greencity.citizen.exception.ConflictException;
import tn.esprit.greencity.citizen.exception.ResourceNotFoundException;
import tn.esprit.greencity.citizen.messaging.Outbox;
import tn.esprit.greencity.citizen.repository.CitizenProfileRepository;
import tn.esprit.greencity.citizen.repository.ComplaintRepository;
import tn.esprit.greencity.citizen.security.CurrentUser;
import tn.esprit.greencity.citizen.security.CurrentUser.Identity;
import tn.esprit.greencity.citizen.security.CurrentUser.Role;
import tn.esprit.greencity.citizen.storage.FileStorage;

@Service
public class ComplaintService {

    private final ComplaintRepository complaintRepository;
    private final CitizenProfileRepository citizenProfileRepository;
    private final Outbox outbox;
    private final FileStorage fileStorage;
    private final CurrentUser currentUser;

    public ComplaintService(
            ComplaintRepository complaintRepository,
            CitizenProfileRepository citizenProfileRepository,
            Outbox outbox,
            FileStorage fileStorage,
            CurrentUser currentUser) {
        this.complaintRepository = complaintRepository;
        this.citizenProfileRepository = citizenProfileRepository;
        this.outbox = outbox;
        this.fileStorage = fileStorage;
        this.currentUser = currentUser;
    }

    @Transactional
    public ComplaintResponse create(CreateComplaintRequest request) {
        String userId = currentUser.requireRole(Role.CITIZEN).userId();

        CitizenProfile profile = citizenProfileRepository.findByKeycloakUserId(userId)
                .orElseThrow(() -> new ConflictException(
                        "Citizen profile is required before submitting a complaint"));

        City homeCity = profile.getCity();
        if (!homeCity.isActive()) {
            throw new ConflictException("Cannot submit a complaint for an inactive city: " + homeCity.getName());
        }

        LocalDateTime now = LocalDateTime.now();
        Complaint complaint = new Complaint();
        complaint.setCitizenKeycloakId(userId);
        complaint.setCity(homeCity);
        complaint.setCategory(request.category());
        complaint.setTitle(request.title().trim());
        complaint.setDescription(request.description().trim());
        complaint.setLatitude(request.latitude());
        complaint.setLongitude(request.longitude());
        complaint.setPriority(request.priority() != null ? request.priority() : Priority.MEDIUM);
        complaint.setStatus(ComplaintStatus.SUBMITTED);
        complaint.setCreatedAt(now);
        complaint.addStatusHistory(null, ComplaintStatus.SUBMITTED, userId, "Complaint submitted", now);

        return ComplaintResponse.from(complaintRepository.save(complaint));
    }

    @Transactional(readOnly = true)
    public Page<ComplaintResponse> findAll(Long cityId, ComplaintStatus status, Pageable pageable) {
        Identity identity = currentUser.requireRole(Role.CITIZEN, Role.ADMIN);
        Long adminCityId = identity.isAdmin() ? identity.requireCity() : null;

        Specification<Complaint> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            if (identity.isCitizen()) {
                predicates.add(cb.equal(root.get("citizenKeycloakId"), identity.userId()));
            }
            if (adminCityId != null) {
                predicates.add(cb.equal(root.get("city").get("id"), adminCityId));
            }
            if (cityId != null) {
                predicates.add(cb.equal(root.get("city").get("id"), cityId));
            }
            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };

        return complaintRepository.findAll(spec, pageable).map(ComplaintResponse::from);
    }

    @Transactional(readOnly = true)
    public ComplaintDetailResponse findById(Long id) {
        Complaint complaint = getComplaintOrThrow(id);
        currentUser.requireOwnerOrAdminOf(complaint.getCitizenKeycloakId(), complaint.getCity().getId());
        return ComplaintDetailResponse.from(complaint);
    }

    @Transactional
    public ComplaintResponse update(Long id, UpdateComplaintRequest request) {
        Complaint complaint = getComplaintOrThrow(id);
        currentUser.requireOwner(complaint.getCitizenKeycloakId());

        if (complaint.getStatus() != ComplaintStatus.SUBMITTED) {
            throw new ConflictException(
                    "Complaint can only be updated while status is SUBMITTED (current: " + complaint.getStatus() + ")");
        }

        complaint.setCategory(request.category());
        complaint.setTitle(request.title().trim());
        complaint.setDescription(request.description().trim());
        complaint.setLatitude(request.latitude());
        complaint.setLongitude(request.longitude());
        if (request.priority() != null) {
            complaint.setPriority(request.priority());
        }

        return ComplaintResponse.from(complaintRepository.save(complaint));
    }

    @Transactional
    public void delete(Long id) {
        Complaint complaint = getComplaintOrThrow(id);
        currentUser.requireOwner(complaint.getCitizenKeycloakId());

        if (complaint.getStatus() != ComplaintStatus.SUBMITTED) {
            throw new ConflictException(
                    "Complaint can only be deleted while status is SUBMITTED (current: " + complaint.getStatus() + ")");
        }

        List<String> files = complaint.getAttachments().stream().map(ReportAttachment::fileName).toList();
        complaintRepository.delete(complaint);
        complaintRepository.flush();
        files.forEach(fileStorage::delete);
    }

    @Transactional
    public ComplaintDetailResponse validate(Long id, ValidateComplaintRequest request) {
        String adminId = currentUser.requireRole(Role.ADMIN).userId();
        Complaint complaint = getComplaintOrThrow(id);
        currentUser.requireAdminOf(complaint.getCity().getId());
        ensureReviewable(complaint);

        ComplaintStatus oldStatus = complaint.getStatus();
        if (request != null && request.priority() != null) {
            complaint.setPriority(request.priority());
        }

        LocalDateTime now = LocalDateTime.now();
        complaint.setStatus(ComplaintStatus.VALIDATED);
        complaint.setValidatedBy(adminId);
        complaint.setValidatedAt(now);
        complaint.addStatusHistory(oldStatus, ComplaintStatus.VALIDATED, adminId, "Complaint validated", now);

        Complaint saved = complaintRepository.save(complaint);

        outbox.add("complaint.validated", "ComplaintValidated", Map.of(
                "complaintId", saved.getId(),
                "cityId", saved.getCity().getId(),
                "title", saved.getTitle(),
                "description", saved.getDescription(),
                "category", saved.getCategory(),
                "priority", saved.getPriority(),
                "latitude", saved.getLatitude(),
                "longitude", saved.getLongitude(),
                "validatedBy", adminId));

        return ComplaintDetailResponse.from(saved);
    }

    @Transactional
    public ComplaintDetailResponse reject(Long id, RejectComplaintRequest request) {
        String adminId = currentUser.requireRole(Role.ADMIN).userId();
        Complaint complaint = getComplaintOrThrow(id);
        currentUser.requireAdminOf(complaint.getCity().getId());
        ensureReviewable(complaint);

        ComplaintStatus oldStatus = complaint.getStatus();
        LocalDateTime now = LocalDateTime.now();
        complaint.setStatus(ComplaintStatus.REJECTED);
        complaint.addStatusHistory(oldStatus, ComplaintStatus.REJECTED, adminId, request.reason().trim(), now);

        return ComplaintDetailResponse.from(complaintRepository.save(complaint));
    }

    /** Tells the citizen that somebody is looking at the complaint, which can no longer be edited from then on. */
    @Transactional
    public ComplaintDetailResponse startReview(Long id) {
        String adminId = currentUser.requireRole(Role.ADMIN).userId();
        Complaint complaint = getComplaintOrThrow(id);
        currentUser.requireAdminOf(complaint.getCity().getId());
        if (complaint.getStatus() != ComplaintStatus.SUBMITTED) {
            throw new ConflictException("Only a SUBMITTED complaint can be taken for review (current: "
                    + complaint.getStatus() + ")");
        }
        complaint.setStatus(ComplaintStatus.UNDER_REVIEW);
        complaint.addStatusHistory(
                ComplaintStatus.SUBMITTED, ComplaintStatus.UNDER_REVIEW, adminId, "Under review", LocalDateTime.now());
        return ComplaintDetailResponse.from(complaintRepository.saveAndFlush(complaint));
    }

    /** The task was cancelled in MS3: the complaint ends as REJECTED, with the reason. */
    @Transactional
    public void closeUnresolved(Long id, String changedBy, String comment) {
        Complaint complaint = getComplaintOrThrow(id);
        ComplaintStatus oldStatus = complaint.getStatus();
        if (oldStatus == ComplaintStatus.REJECTED || oldStatus == ComplaintStatus.RESOLVED) {
            return;
        }
        complaint.setStatus(ComplaintStatus.REJECTED);
        complaint.addStatusHistory(oldStatus, ComplaintStatus.REJECTED, changedBy, comment, LocalDateTime.now());
    }

    /** Follows the task in MS3. Events may arrive late, so the status never goes backwards. */
    @Transactional
    public void advance(Long id, ComplaintStatus newStatus, String changedBy, String comment) {
        Complaint complaint = getComplaintOrThrow(id);
        ComplaintStatus oldStatus = complaint.getStatus();
        if (oldStatus == ComplaintStatus.REJECTED || oldStatus.compareTo(newStatus) >= 0) {
            return;
        }
        complaint.setStatus(newStatus);
        complaint.addStatusHistory(oldStatus, newStatus, changedBy, comment, LocalDateTime.now());
    }

    private void ensureReviewable(Complaint complaint) {
        if (complaint.getStatus() != ComplaintStatus.SUBMITTED
                && complaint.getStatus() != ComplaintStatus.UNDER_REVIEW) {
            throw new ConflictException(
                    "Complaint can only be validated or rejected from SUBMITTED or UNDER_REVIEW status (current: "
                            + complaint.getStatus() + ")");
        }
    }

    private Complaint getComplaintOrThrow(Long id) {
        return complaintRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Complaint not found with id: " + id));
    }
}
