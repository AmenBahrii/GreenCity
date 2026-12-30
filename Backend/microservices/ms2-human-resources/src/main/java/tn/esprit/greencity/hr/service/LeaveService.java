package tn.esprit.greencity.hr.service;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.greencity.hr.dto.LeaveResponse;
import tn.esprit.greencity.hr.dto.SubmitLeaveRequest;
import tn.esprit.greencity.hr.entity.Employee;
import tn.esprit.greencity.hr.entity.LeaveRequest;
import tn.esprit.greencity.hr.entity.LeaveStatus;
import tn.esprit.greencity.hr.exception.BadRequestException;
import tn.esprit.greencity.hr.exception.ConflictException;
import tn.esprit.greencity.hr.exception.ForbiddenException;
import tn.esprit.greencity.hr.exception.ResourceNotFoundException;
import tn.esprit.greencity.hr.repository.LeaveRequestRepository;
import tn.esprit.greencity.hr.security.CurrentUser;
import tn.esprit.greencity.hr.security.CurrentUser.Identity;
import tn.esprit.greencity.hr.security.CurrentUser.Role;

@Service
public class LeaveService {

    private static final Set<LeaveStatus> OPEN = Set.of(LeaveStatus.PENDING, LeaveStatus.APPROVED);

    private final LeaveRequestRepository leaves;
    private final EmployeeAccess access;
    private final CurrentUser currentUser;
    private final Clock clock;

    public LeaveService(LeaveRequestRepository leaves, EmployeeAccess access, CurrentUser currentUser, Clock clock) {
        this.leaves = leaves;
        this.access = access;
        this.currentUser = currentUser;
        this.clock = clock;
    }

    /** An administrator sees the requests of their city, an employee their own. */
    @Transactional
    public List<LeaveResponse> findAll() {
        Identity user = currentUser.requireRole(Role.ADMIN, Role.EMPLOYEE);
        List<LeaveRequest> found = user.isAdmin()
                ? leaves.findByEmployeeCityIdOrderByStartDateDesc(user.requireCity())
                : leaves.findByEmployeeIdOrderByStartDateDesc(access.requireMe().getId());
        return found.stream().map(LeaveResponse::from).toList();
    }

    @Transactional
    public LeaveResponse submit(SubmitLeaveRequest request) {
        Employee me = access.requireMe();
        if (request.endDate().isBefore(request.startDate())) {
            throw new BadRequestException("The last day must not be before the first day");
        }
        if (leaves.existsByEmployeeIdAndStatusInAndStartDateLessThanEqualAndEndDateGreaterThanEqual(
                me.getId(), OPEN, request.endDate(), request.startDate())) {
            throw new ConflictException("You already asked for leave on some of these days");
        }
        return LeaveResponse.from(leaves.save(
                new LeaveRequest(me, request.startDate(), request.endDate(), request.reason().trim())));
    }

    /** Approved leave removes the employee from MS5's suggestions on those days. */
    @Transactional
    public LeaveResponse decide(Long id, boolean approved) {
        currentUser.requireRole(Role.ADMIN);
        LeaveRequest leave = get(id);
        String administratorId = currentUser.requireAdminOf(leave.getEmployee().getCityId()).userId();
        if (leave.getStatus() != LeaveStatus.PENDING) {
            throw new ConflictException("This request is already " + leave.getStatus());
        }
        leave.decide(approved ? LeaveStatus.APPROVED : LeaveStatus.REJECTED, administratorId);
        return LeaveResponse.from(leave);
    }

    @Transactional
    public LeaveResponse cancel(Long id) {
        Employee me = access.requireMe();
        LeaveRequest leave = get(id);
        if (!leave.getEmployee().getId().equals(me.getId())) {
            throw new ForbiddenException("Access denied: this is another employee's request");
        }
        boolean started = !leave.getStartDate().isAfter(LocalDate.now(clock));
        if (!OPEN.contains(leave.getStatus()) || leave.getStatus() == LeaveStatus.APPROVED && started) {
            throw new ConflictException("This leave can no longer be cancelled");
        }
        leave.cancel();
        return LeaveResponse.from(leave);
    }

    private LeaveRequest get(Long id) {
        return leaves.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Leave request not found with id: " + id));
    }
}
