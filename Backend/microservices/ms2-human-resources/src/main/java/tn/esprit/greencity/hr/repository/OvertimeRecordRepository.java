package tn.esprit.greencity.hr.repository;

import java.time.LocalDate;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import tn.esprit.greencity.hr.entity.OvertimeRecord;

public interface OvertimeRecordRepository extends JpaRepository<OvertimeRecord, Long> {

    List<OvertimeRecord> findByEmployeeCityIdOrderByDateDesc(Long cityId);

    List<OvertimeRecord> findByEmployeeIdOrderByDateDesc(Long employeeId);

    List<OvertimeRecord> findByEmployeeCityIdAndApprovedTrueAndDateBetween(Long cityId, LocalDate from, LocalDate to);
}
