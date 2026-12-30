package tn.esprit.greencity.hr.service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.greencity.hr.dto.AttendanceResponse;
import tn.esprit.greencity.hr.entity.Attendance;
import tn.esprit.greencity.hr.entity.AttendanceStatus;
import tn.esprit.greencity.hr.entity.Employee;
import tn.esprit.greencity.hr.entity.EmploymentStatus;
import tn.esprit.greencity.hr.entity.LeaveStatus;
import tn.esprit.greencity.hr.entity.OvertimeRecord;
import tn.esprit.greencity.hr.entity.WorkSchedule;
import tn.esprit.greencity.hr.exception.ConflictException;
import tn.esprit.greencity.hr.repository.AttendanceRepository;
import tn.esprit.greencity.hr.repository.EmployeeRepository;
import tn.esprit.greencity.hr.repository.LeaveRequestRepository;
import tn.esprit.greencity.hr.repository.OvertimeRecordRepository;
import tn.esprit.greencity.hr.security.CurrentUser;
import tn.esprit.greencity.hr.security.CurrentUser.Role;

@Service
public class AttendanceService {

    private static final int LATE_AFTER_MINUTES = 10;
    /** The break is deducted only from a presence longer than this. */
    private static final int BREAK_AFTER_MINUTES = 240;
    /** Leaving a few minutes late is not overtime. */
    private static final int OVERTIME_FROM_MINUTES = 15;

    private final AttendanceRepository attendances;
    private final EmployeeRepository employees;
    private final LeaveRequestRepository leaves;
    private final OvertimeRecordRepository overtime;
    private final EmployeeAccess access;
    private final CurrentUser currentUser;
    private final Clock clock;

    public AttendanceService(
            AttendanceRepository attendances,
            EmployeeRepository employees,
            LeaveRequestRepository leaves,
            OvertimeRecordRepository overtime,
            EmployeeAccess access,
            CurrentUser currentUser,
            Clock clock) {
        this.attendances = attendances;
        this.employees = employees;
        this.leaves = leaves;
        this.overtime = overtime;
        this.access = access;
        this.currentUser = currentUser;
        this.clock = clock;
    }

    @Transactional
    public AttendanceResponse checkIn(Long employeeId) {
        Employee employee = access.requireSelf(employeeId);
        if (employee.getEmploymentStatus() != EmploymentStatus.ACTIVE) {
            throw new ConflictException("Only an active employee can check in: " + employee.getEmploymentStatus());
        }
        LocalDate today = LocalDate.now(clock);
        if (attendances.findByEmployeeIdAndDate(employeeId, today).isPresent()) {
            throw new ConflictException("You have already checked in today");
        }
        if (onLeave(employee.getCityId(), today).contains(employeeId)) {
            throw new ConflictException("You are on leave today");
        }
        LocalTime now = now();
        boolean late = employee.scheduleOn(today.getDayOfWeek())
                .filter(schedule -> now.isAfter(schedule.getStartTime().plusMinutes(LATE_AFTER_MINUTES)))
                .isPresent();
        return AttendanceResponse.from(attendances.save(new Attendance(
                employee, today, now, late ? AttendanceStatus.LATE : AttendanceStatus.PRESENT)));
    }

    /** Overtime found here waits for the administrator before it counts. */
    @Transactional
    public AttendanceResponse checkOut(Long employeeId) {
        Employee employee = access.requireSelf(employeeId);
        LocalDate today = LocalDate.now(clock);
        Attendance attendance = attendances.findByEmployeeIdAndDate(employeeId, today)
                .orElseThrow(() -> new ConflictException("You have not checked in today"));
        if (attendance.getCheckOut() != null) {
            throw new ConflictException("You have already checked out today");
        }
        LocalTime now = now();
        Optional<WorkSchedule> schedule = employee.scheduleOn(today.getDayOfWeek());
        int pause = schedule.map(WorkSchedule::getBreakDuration).orElse(0);
        long present = ChronoUnit.MINUTES.between(attendance.getCheckIn(), now);
        long worked = present > BREAK_AFTER_MINUTES ? present - pause : present;
        long planned = schedule
                .map(s -> ChronoUnit.MINUTES.between(s.getStartTime(), s.getEndTime()) - pause)
                .orElse(0L);
        long extra = worked - planned >= OVERTIME_FROM_MINUTES ? worked - planned : 0;
        attendance.checkOut(now, hours(worked), hours(extra));
        if (extra > 0) {
            overtime.save(new OvertimeRecord(employee, today, hours(extra),
                    "Present from " + attendance.getCheckIn() + " to " + now, false));
        }
        return AttendanceResponse.from(attendance);
    }

    /** The last days of one employee. */
    @Transactional
    public List<AttendanceResponse> findRecent(Long employeeId) {
        access.requireVisible(employeeId);
        return attendances.findTop31ByEmployeeIdOrderByDateDesc(employeeId).stream()
                .map(AttendanceResponse::from)
                .toList();
    }

    /** Everybody employed in the city on one day, present or not. */
    @Transactional(readOnly = true)
    public List<AttendanceResponse> findDay(LocalDate requested) {
        Long cityId = currentUser.requireRole(Role.ADMIN).requireCity();
        LocalDate date = requested != null ? requested : LocalDate.now(clock);
        Map<Long, Attendance> present = attendances.findByEmployeeCityIdAndDate(cityId, date).stream()
                .collect(Collectors.toMap(attendance -> attendance.getEmployee().getId(), Function.identity()));
        Set<Long> onLeave = onLeave(cityId, date);
        return employees.findByCityIdOrderByLastNameAscFirstNameAsc(cityId).stream()
                .filter(employee -> present.containsKey(employee.getId())
                        || employee.getEmploymentStatus() == EmploymentStatus.ACTIVE
                                && !employee.getHireDate().isAfter(date))
                .map(employee -> present.containsKey(employee.getId())
                        ? AttendanceResponse.from(present.get(employee.getId()))
                        : AttendanceResponse.without(employee, date,
                                onLeave.contains(employee.getId()) ? AttendanceStatus.ON_LEAVE
                                        : missed(employee, date) ? AttendanceStatus.ABSENT : null))
                .toList();
    }

    /** Absent once the working hours of that day are over. */
    private boolean missed(Employee employee, LocalDate date) {
        return employee.scheduleOn(date.getDayOfWeek())
                .filter(schedule -> date.atTime(schedule.getEndTime()).isBefore(LocalDateTime.now(clock)))
                .isPresent();
    }

    private Set<Long> onLeave(Long cityId, LocalDate date) {
        return leaves.findByEmployeeCityIdAndStatusAndEndDateGreaterThanEqual(cityId, LeaveStatus.APPROVED, date).stream()
                .filter(leave -> leave.covers(date))
                .map(leave -> leave.getEmployee().getId())
                .collect(Collectors.toSet());
    }

    private LocalTime now() {
        return LocalTime.now(clock).truncatedTo(ChronoUnit.MINUTES);
    }

    private static double hours(long minutes) {
        return Math.round(minutes / 0.6) / 100.0;
    }
}
