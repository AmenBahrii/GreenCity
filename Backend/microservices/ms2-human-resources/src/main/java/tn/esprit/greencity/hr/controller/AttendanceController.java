package tn.esprit.greencity.hr.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.LocalDate;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tn.esprit.greencity.hr.dto.AttendanceResponse;
import tn.esprit.greencity.hr.service.AttendanceService;

@RestController
@RequestMapping("/api/v1/employees")
@Tag(name = "Attendance")
public class AttendanceController {

    private final AttendanceService attendanceService;

    public AttendanceController(AttendanceService attendanceService) {
        this.attendanceService = attendanceService;
    }

    @GetMapping("/attendance")
    @Operation(summary = "Who is present, late, absent or on leave on a day, today by default (ADMIN)")
    public List<AttendanceResponse> findDay(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return attendanceService.findDay(date);
    }

    @GetMapping("/{id}/attendance")
    @Operation(summary = "The last days of an employee (ADMIN of the city, or the EMPLOYEE themselves)")
    public List<AttendanceResponse> findRecent(@PathVariable Long id) {
        return attendanceService.findRecent(id);
    }

    @PostMapping("/{id}/attendance/check-in")
    @Operation(summary = "Start the working day (the EMPLOYEE themselves)")
    public AttendanceResponse checkIn(@PathVariable Long id) {
        return attendanceService.checkIn(id);
    }

    @PostMapping("/{id}/attendance/check-out")
    @Operation(summary = "End the working day; overtime is sent for approval (the EMPLOYEE themselves)")
    public AttendanceResponse checkOut(@PathVariable Long id) {
        return attendanceService.checkOut(id);
    }
}
