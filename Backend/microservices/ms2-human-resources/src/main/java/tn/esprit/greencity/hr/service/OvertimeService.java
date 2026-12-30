package tn.esprit.greencity.hr.service;

import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.greencity.hr.dto.OvertimeResponse;
import tn.esprit.greencity.hr.entity.OvertimeRecord;
import tn.esprit.greencity.hr.exception.ConflictException;
import tn.esprit.greencity.hr.exception.ResourceNotFoundException;
import tn.esprit.greencity.hr.repository.OvertimeRecordRepository;
import tn.esprit.greencity.hr.security.CurrentUser;
import tn.esprit.greencity.hr.security.CurrentUser.Identity;
import tn.esprit.greencity.hr.security.CurrentUser.Role;

@Service
public class OvertimeService {

    private final OvertimeRecordRepository records;
    private final EmployeeAccess access;
    private final CurrentUser currentUser;

    public OvertimeService(OvertimeRecordRepository records, EmployeeAccess access, CurrentUser currentUser) {
        this.records = records;
        this.access = access;
        this.currentUser = currentUser;
    }

    /** An administrator sees the overtime of their city, an employee their own. */
    @Transactional
    public List<OvertimeResponse> findAll() {
        Identity user = currentUser.requireRole(Role.ADMIN, Role.EMPLOYEE);
        List<OvertimeRecord> found = user.isAdmin()
                ? records.findByEmployeeCityIdOrderByDateDesc(user.requireCity())
                : records.findByEmployeeIdOrderByDateDesc(access.requireMe().getId());
        return found.stream().map(OvertimeResponse::from).toList();
    }

    /** Approved overtime lowers the employee's score in MS5. Refused overtime is removed; the attendance keeps the hours. */
    @Transactional
    public void decide(Long id, boolean approved) {
        currentUser.requireRole(Role.ADMIN);
        OvertimeRecord record = records.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Overtime not found with id: " + id));
        currentUser.requireAdminOf(record.getEmployee().getCityId());
        if (record.isApproved()) {
            throw new ConflictException("This overtime is already approved");
        }
        if (approved) {
            record.approve();
        } else {
            records.delete(record);
        }
    }
}
