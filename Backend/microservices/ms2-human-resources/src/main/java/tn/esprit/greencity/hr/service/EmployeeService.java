package tn.esprit.greencity.hr.service;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.greencity.hr.dto.AvailabilityResponse;
import tn.esprit.greencity.hr.dto.EmployeeRequest;
import tn.esprit.greencity.hr.dto.EmployeeResponse;
import tn.esprit.greencity.hr.dto.EmployeeSpecialtyRequest;
import tn.esprit.greencity.hr.dto.WorkScheduleRequest;
import tn.esprit.greencity.hr.entity.Employee;
import tn.esprit.greencity.hr.entity.EmploymentStatus;
import tn.esprit.greencity.hr.entity.LeaveRequest;
import tn.esprit.greencity.hr.entity.LeaveStatus;
import tn.esprit.greencity.hr.entity.OvertimeRecord;
import tn.esprit.greencity.hr.entity.Specialty;
import tn.esprit.greencity.hr.exception.BadRequestException;
import tn.esprit.greencity.hr.exception.ConflictException;
import tn.esprit.greencity.hr.exception.ResourceNotFoundException;
import tn.esprit.greencity.hr.repository.EmployeeRepository;
import tn.esprit.greencity.hr.repository.LeaveRequestRepository;
import tn.esprit.greencity.hr.repository.OvertimeRecordRepository;
import tn.esprit.greencity.hr.repository.SpecialtyRepository;
import tn.esprit.greencity.hr.security.CurrentUser;
import tn.esprit.greencity.hr.security.CurrentUser.Role;

@Service
public class EmployeeService {

    /** How far ahead a first free day is searched. */
    private static final int DAYS_AHEAD = 7;
    private static final int OVERTIME_PERIOD_DAYS = 30;

    private final EmployeeRepository employees;
    private final SpecialtyRepository specialties;
    private final LeaveRequestRepository leaves;
    private final OvertimeRecordRepository overtime;
    private final CurrentUser currentUser;

    public EmployeeService(
            EmployeeRepository employees,
            SpecialtyRepository specialties,
            LeaveRequestRepository leaves,
            OvertimeRecordRepository overtime,
            CurrentUser currentUser) {
        this.employees = employees;
        this.specialties = specialties;
        this.leaves = leaves;
        this.overtime = overtime;
        this.currentUser = currentUser;
    }

    @Transactional(readOnly = true)
    public List<EmployeeResponse> findAll() {
        Long cityId = currentUser.requireRole(Role.ADMIN).requireCity();
        return employees.findByCityIdOrderByLastNameAscFirstNameAsc(cityId).stream()
                .map(EmployeeResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public EmployeeResponse findById(Long id) {
        return EmployeeResponse.from(getOfMyCity(id));
    }

    /** On the first sign-in, links the account to the employee registered with the same verified email. */
    @Transactional
    public EmployeeResponse findMe() {
        String userId = currentUser.requireRole(Role.EMPLOYEE).userId();
        Employee employee = employees.findByKeycloakUserId(userId)
                .or(() -> currentUser.verifiedEmail()
                        .flatMap(employees::findByEmailIgnoreCase)
                        .filter(found -> found.getKeycloakUserId() == null))
                .orElseThrow(() -> new ResourceNotFoundException(
                        "No employee is registered for this account. Ask your administrator"));
        employee.setKeycloakUserId(userId);
        return EmployeeResponse.from(employee);
    }

    @Transactional
    public EmployeeResponse create(EmployeeRequest request) {
        Long cityId = currentUser.requireRole(Role.ADMIN).requireCity();
        String email = request.email().trim();
        if (employees.existsByEmailIgnoreCase(email)) {
            throw new ConflictException("An employee already uses the email " + email);
        }
        return EmployeeResponse.from(employees.save(new Employee(request.firstName().trim(),
                request.lastName().trim(), email, request.phone(), cityId, request.hireDate())));
    }

    @Transactional
    public EmployeeResponse changeStatus(Long id, EmploymentStatus status) {
        Employee employee = getOfMyCity(id);
        employee.setEmploymentStatus(status);
        return EmployeeResponse.from(employee);
    }

    @Transactional
    public EmployeeResponse addSpecialty(Long id, EmployeeSpecialtyRequest request) {
        Employee employee = getOfMyCity(id);
        Specialty specialty = specialties.findById(request.specialtyId())
                .orElseThrow(() -> new ResourceNotFoundException("Specialty not found with id: " + request.specialtyId()));
        if (employee.getSpecialties().stream().anyMatch(s -> s.getSpecialty().getId().equals(specialty.getId()))) {
            throw new ConflictException("This employee already has the specialty " + specialty.getName());
        }
        employee.addSpecialty(specialty, request.experienceLevel(), request.certified());
        return EmployeeResponse.from(employee);
    }

    @Transactional
    public EmployeeResponse addSchedule(Long id, WorkScheduleRequest request) {
        Employee employee = getOfMyCity(id);
        if (!request.endTime().isAfter(request.startTime())) {
            throw new BadRequestException("The end time must be after the start time");
        }
        if (employee.worksOn(request.workingDay())) {
            throw new ConflictException("This employee already has working hours on " + request.workingDay());
        }
        employee.addSchedule(request.workingDay(), request.startTime(), request.endTime(), request.breakDuration());
        return EmployeeResponse.from(employee);
    }

    /** Active employees with a working day, free of approved leave, in the week that starts on the given date. */
    @Transactional(readOnly = true)
    public List<AvailabilityResponse> findAvailable(Long cityId, String specialty, LocalDate date) {
        currentUser.requireAdminOf(cityId);
        Map<Long, List<LeaveRequest>> leavesByEmployee = leaves
                .findByEmployeeCityIdAndStatusAndEndDateGreaterThanEqual(cityId, LeaveStatus.APPROVED, date).stream()
                .collect(Collectors.groupingBy(leave -> leave.getEmployee().getId()));
        Map<Long, Double> overtimeByEmployee = overtime
                .findByEmployeeCityIdAndApprovedTrueAndDateBetween(cityId, date.minusDays(OVERTIME_PERIOD_DAYS), date)
                .stream()
                .collect(Collectors.groupingBy(record -> record.getEmployee().getId(),
                        Collectors.summingDouble(OvertimeRecord::getHours)));

        return employees.findByCityIdAndEmploymentStatus(cityId, EmploymentStatus.ACTIVE).stream()
                .filter(employee -> specialty == null || employee.getSpecialties().stream()
                        .anyMatch(s -> s.getSpecialty().getName().equalsIgnoreCase(specialty)))
                .flatMap(employee -> firstFreeDay(employee, leavesByEmployee.getOrDefault(employee.getId(), List.of()), date)
                        .map(day -> new AvailabilityResponse(
                                employee.getId(),
                                employee.getFirstName(),
                                employee.getLastName(),
                                day,
                                overtimeByEmployee.getOrDefault(employee.getId(), 0.0),
                                employee.getSpecialties().stream().map(EmployeeResponse.Skill::from).toList()))
                        .stream())
                .toList();
    }

    private static Optional<LocalDate> firstFreeDay(Employee employee, List<LeaveRequest> leaves, LocalDate from) {
        return IntStream.range(0, DAYS_AHEAD)
                .mapToObj(from::plusDays)
                .filter(day -> employee.worksOn(day.getDayOfWeek()))
                .filter(day -> leaves.stream().noneMatch(leave -> leave.covers(day)))
                .findFirst();
    }

    private Employee getOfMyCity(Long id) {
        currentUser.requireRole(Role.ADMIN);
        Employee employee = employees.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Employee not found with id: " + id));
        currentUser.requireAdminOf(employee.getCityId());
        return employee;
    }
}
