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

@Entity
@Table(name = "employee_specialties", uniqueConstraints = @UniqueConstraint(columnNames = {"employee_id", "specialty_id"}))
public class EmployeeSpecialty {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "employee_id", nullable = false)
    private Employee employee;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "specialty_id", nullable = false)
    private Specialty specialty;

    @Enumerated(EnumType.STRING)
    @Column(name = "experience_level", nullable = false, length = 20)
    private ExperienceLevel experienceLevel;

    @Column(nullable = false)
    private boolean certified;

    protected EmployeeSpecialty() {
    }

    EmployeeSpecialty(Employee employee, Specialty specialty, ExperienceLevel experienceLevel, boolean certified) {
        this.employee = employee;
        this.specialty = specialty;
        this.experienceLevel = experienceLevel;
        this.certified = certified;
    }

    public Specialty getSpecialty() {
        return specialty;
    }

    public ExperienceLevel getExperienceLevel() {
        return experienceLevel;
    }

    public boolean isCertified() {
        return certified;
    }
}
