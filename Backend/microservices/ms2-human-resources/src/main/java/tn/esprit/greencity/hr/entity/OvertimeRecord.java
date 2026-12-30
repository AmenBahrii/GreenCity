package tn.esprit.greencity.hr.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDate;

@Entity
@Table(name = "overtime_records")
public class OvertimeRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "employee_id", nullable = false)
    private Employee employee;

    @Column(nullable = false)
    private LocalDate date;

    @Column(nullable = false)
    private Double hours;

    @Column(length = 300)
    private String reason;

    @Column(nullable = false)
    private boolean approved;

    protected OvertimeRecord() {
    }

    public OvertimeRecord(Employee employee, LocalDate date, double hours, String reason, boolean approved) {
        this.employee = employee;
        this.date = date;
        this.hours = hours;
        this.reason = reason;
        this.approved = approved;
    }

    public void approve() {
        this.approved = true;
    }

    public boolean isApproved() {
        return approved;
    }

    public Long getId() {
        return id;
    }

    public LocalDate getDate() {
        return date;
    }

    public String getReason() {
        return reason;
    }

    public Employee getEmployee() {
        return employee;
    }

    public Double getHours() {
        return hours;
    }
}
