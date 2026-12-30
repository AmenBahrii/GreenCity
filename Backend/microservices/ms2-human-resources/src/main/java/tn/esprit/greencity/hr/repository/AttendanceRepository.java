package tn.esprit.greencity.hr.repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import tn.esprit.greencity.hr.entity.Attendance;

public interface AttendanceRepository extends JpaRepository<Attendance, Long> {

    Optional<Attendance> findByEmployeeIdAndDate(Long employeeId, LocalDate date);

    List<Attendance> findTop31ByEmployeeIdOrderByDateDesc(Long employeeId);

    List<Attendance> findByEmployeeCityIdAndDate(Long cityId, LocalDate date);
}
