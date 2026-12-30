package tn.esprit.greencity.hr.repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import org.springframework.data.jpa.repository.JpaRepository;
import tn.esprit.greencity.hr.entity.LeaveRequest;
import tn.esprit.greencity.hr.entity.LeaveStatus;

public interface LeaveRequestRepository extends JpaRepository<LeaveRequest, Long> {

    List<LeaveRequest> findByEmployeeCityIdOrderByStartDateDesc(Long cityId);

    List<LeaveRequest> findByEmployeeIdOrderByStartDateDesc(Long employeeId);

    /** Whether the employee has a request that shares at least one day with the period. */
    boolean existsByEmployeeIdAndStatusInAndStartDateLessThanEqualAndEndDateGreaterThanEqual(
            Long employeeId, Set<LeaveStatus> statuses, LocalDate periodEnd, LocalDate periodStart);

    List<LeaveRequest> findByEmployeeCityIdAndStatusAndEndDateGreaterThanEqual(
            Long cityId, LeaveStatus status, LocalDate date);
}
