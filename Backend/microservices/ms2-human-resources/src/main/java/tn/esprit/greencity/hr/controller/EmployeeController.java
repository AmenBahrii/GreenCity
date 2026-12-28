package tn.esprit.greencity.hr.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import tn.esprit.greencity.hr.dto.AvailabilityResponse;
import tn.esprit.greencity.hr.dto.EmployeeRequest;
import tn.esprit.greencity.hr.dto.EmployeeResponse;
import tn.esprit.greencity.hr.dto.EmployeeSpecialtyRequest;
import tn.esprit.greencity.hr.dto.EmploymentStatusRequest;
import tn.esprit.greencity.hr.dto.WorkScheduleRequest;
import tn.esprit.greencity.hr.service.EmployeeService;

@RestController
@RequestMapping("/api/v1/employees")
@Tag(name = "Employees")
public class EmployeeController {

    private final EmployeeService employeeService;

    public EmployeeController(EmployeeService employeeService) {
        this.employeeService = employeeService;
    }

    @GetMapping
    @Operation(summary = "List the employees of the administrator's city (ADMIN)")
    public List<EmployeeResponse> findAll() {
        return employeeService.findAll();
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get an employee (ADMIN of the city)")
    public EmployeeResponse findById(@PathVariable Long id) {
        return employeeService.findById(id);
    }

    @GetMapping("/me")
    @Operation(summary = "Get the signed-in employee's own record (EMPLOYEE)")
    public EmployeeResponse findMe() {
        return employeeService.findMe();
    }

    @GetMapping("/availability")
    @Operation(summary = "Active employees and their first free day within a week (ADMIN of the city)")
    public List<AvailabilityResponse> findAvailable(
            @RequestParam Long cityId,
            @RequestParam(required = false) String specialty,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return employeeService.findAvailable(cityId, specialty, date != null ? date : LocalDate.now());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Register an employee in the administrator's city (ADMIN)")
    public EmployeeResponse create(@Valid @RequestBody EmployeeRequest request) {
        return employeeService.create(request);
    }

    @PatchMapping("/{id}/status")
    @Operation(summary = "Change the employment status (ADMIN of the city)")
    public EmployeeResponse changeStatus(@PathVariable Long id, @Valid @RequestBody EmploymentStatusRequest request) {
        return employeeService.changeStatus(id, request.status());
    }

    @PostMapping("/{id}/specialties")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Add a specialty to an employee (ADMIN of the city)")
    public EmployeeResponse addSpecialty(@PathVariable Long id, @Valid @RequestBody EmployeeSpecialtyRequest request) {
        return employeeService.addSpecialty(id, request);
    }

    @PostMapping("/{id}/schedules")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Add the working hours of one weekday (ADMIN of the city)")
    public EmployeeResponse addSchedule(@PathVariable Long id, @Valid @RequestBody WorkScheduleRequest request) {
        return employeeService.addSchedule(id, request);
    }
}
