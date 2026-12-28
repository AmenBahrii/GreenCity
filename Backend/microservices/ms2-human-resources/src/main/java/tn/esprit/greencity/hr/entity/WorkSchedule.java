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
import java.time.DayOfWeek;
import java.time.LocalTime;

@Entity
@Table(name = "work_schedules", uniqueConstraints = @UniqueConstraint(columnNames = {"employee_id", "working_day"}))
public class WorkSchedule {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "employee_id", nullable = false)
    private Employee employee;

    @Enumerated(EnumType.STRING)
    @Column(name = "working_day", nullable = false, length = 10)
    private DayOfWeek workingDay;

    @Column(name = "start_time", nullable = false)
    private LocalTime startTime;

    @Column(name = "end_time", nullable = false)
    private LocalTime endTime;

    /** In minutes. */
    @Column(name = "break_duration", nullable = false)
    private Integer breakDuration;

    protected WorkSchedule() {
    }

    WorkSchedule(Employee employee, DayOfWeek workingDay, LocalTime startTime, LocalTime endTime, int breakDuration) {
        this.employee = employee;
        this.workingDay = workingDay;
        this.startTime = startTime;
        this.endTime = endTime;
        this.breakDuration = breakDuration;
    }

    public DayOfWeek getWorkingDay() {
        return workingDay;
    }

    public LocalTime getStartTime() {
        return startTime;
    }

    public LocalTime getEndTime() {
        return endTime;
    }

    public Integer getBreakDuration() {
        return breakDuration;
    }
}
