package tn.esprit.greencity.hr.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.LocalDate;
import java.time.LocalTime;

/** One day of presence. Absences and leave are not stored: they follow from the working hours and the leave requests. */
@Entity
@Table(name = "attendances", uniqueConstraints = @UniqueConstraint(columnNames = {"employee_id", "date"}))
public class Attendance {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "employee_id", nullable = false)
    private Employee employee;

    @Column(nullable = false)
    private LocalDate date;

    @Column(name = "check_in", nullable = false)
    private LocalTime checkIn;

    @Column(name = "check_out")
    private LocalTime checkOut;

    @Column(name = "worked_hours")
    private Double workedHours;

    @Column(name = "overtime_hours")
    private Double overtimeHours;

    @Enumerated(EnumType.STRING)
    @Column(name = "attendance_status", nullable = false, length = 20)
    private AttendanceStatus attendanceStatus;

    protected Attendance() {
    }

    public Attendance(Employee employee, LocalDate date, LocalTime checkIn, AttendanceStatus attendanceStatus) {
        this.employee = employee;
        this.date = date;
        this.checkIn = checkIn;
        this.attendanceStatus = attendanceStatus;
    }

    public void checkOut(LocalTime time, double worked, double overtime) {
        this.checkOut = time;
        this.workedHours = worked;
        this.overtimeHours = overtime;
    }

    public Long getId() {
        return id;
    }

    public Employee getEmployee() {
        return employee;
    }

    public LocalDate getDate() {
        return date;
    }

    public LocalTime getCheckIn() {
        return checkIn;
    }

    public LocalTime getCheckOut() {
        return checkOut;
    }

    public Double getWorkedHours() {
        return workedHours;
    }

    public Double getOvertimeHours() {
        return overtimeHours;
    }

    public AttendanceStatus getAttendanceStatus() {
        return attendanceStatus;
    }
}
