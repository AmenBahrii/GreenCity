package tn.esprit.greencity.citizen.repository;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import tn.esprit.greencity.citizen.entity.ReportAttachment;

public interface ReportAttachmentRepository extends JpaRepository<ReportAttachment, Long> {

    List<ReportAttachment> findByComplaintIdOrderByUploadedAtAscIdAsc(Long complaintId);

    Optional<ReportAttachment> findByIdAndComplaintId(Long id, Long complaintId);
}
