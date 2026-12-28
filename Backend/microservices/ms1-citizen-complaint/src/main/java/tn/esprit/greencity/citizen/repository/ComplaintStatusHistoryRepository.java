package tn.esprit.greencity.citizen.repository;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import tn.esprit.greencity.citizen.entity.ComplaintStatusHistory;

public interface ComplaintStatusHistoryRepository extends JpaRepository<ComplaintStatusHistory, Long> {

    List<ComplaintStatusHistory> findByComplaintIdOrderByChangedAtAscIdAsc(Long complaintId);
}
