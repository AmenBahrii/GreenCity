package tn.esprit.greencity.hr.repository;

import java.time.LocalDate;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import tn.esprit.greencity.hr.entity.LeaveRequest;
import tn.esprit.greencity.hr.entity.LeaveStatus;

public interface LeaveRequestRepository extends JpaRepository<LeaveRequest, Long> {

    List<LeaveRequest> findByEmployeeCityIdAndStatusAndEndDateGreaterThanEqual(
            Long cityId, LeaveStatus status, LocalDate date);
}
