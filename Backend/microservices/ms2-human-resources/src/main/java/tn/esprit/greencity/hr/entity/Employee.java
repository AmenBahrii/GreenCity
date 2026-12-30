package tn.esprit.greencity.hr.entity;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Entity
@Table(name = "employees")
public class Employee {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Null until the employee signs in for the first time with the same email. */
    @Column(name = "keycloak_user_id", unique = true, length = 100)
    private String keycloakUserId;

    @Column(name = "first_name", nullable = false, length = 80)
    private String firstName;

    @Column(name = "last_name", nullable = false, length = 80)
    private String lastName;

    @Column(nullable = false, unique = true, length = 160)
    private String email;

    @Column(length = 30)
    private String phone;

    /** Id of a City in MS1. */
    @Column(name = "city_id", nullable = false)
    private Long cityId;

    @Column(name = "hire_date", nullable = false)
    private LocalDate hireDate;

    @Enumerated(EnumType.STRING)
    @Column(name = "employment_status", nullable = false, length = 20)
    private EmploymentStatus employmentStatus = EmploymentStatus.ACTIVE;

    @OneToMany(mappedBy = "employee", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id")
    private List<EmployeeSpecialty> specialties = new ArrayList<>();

    @OneToMany(mappedBy = "employee", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id")
    private List<WorkSchedule> schedules = new ArrayList<>();

    protected Employee() {
    }

    public Employee(String firstName, String lastName, String email, String phone, Long cityId, LocalDate hireDate) {
        this.firstName = firstName;
        this.lastName = lastName;
        this.email = email;
        this.phone = phone;
        this.cityId = cityId;
        this.hireDate = hireDate;
    }

    public void addSpecialty(Specialty specialty, ExperienceLevel level, boolean certified) {
        specialties.add(new EmployeeSpecialty(this, specialty, level, certified));
    }

    public void addSchedule(DayOfWeek day, LocalTime start, LocalTime end, int breakMinutes) {
        schedules.add(new WorkSchedule(this, day, start, end, breakMinutes));
    }

    public Optional<WorkSchedule> scheduleOn(DayOfWeek day) {
        return schedules.stream().filter(schedule -> schedule.getWorkingDay() == day).findFirst();
    }

    public boolean worksOn(DayOfWeek day) {
        return scheduleOn(day).isPresent();
    }

    public String fullName() {
        return firstName + " " + lastName;
    }

    public Long getId() {
        return id;
    }

    public String getKeycloakUserId() {
        return keycloakUserId;
    }

    public void setKeycloakUserId(String keycloakUserId) {
        this.keycloakUserId = keycloakUserId;
    }

    public String getFirstName() {
        return firstName;
    }

    public String getLastName() {
        return lastName;
    }

    public String getEmail() {
        return email;
    }

    public String getPhone() {
        return phone;
    }

    public Long getCityId() {
        return cityId;
    }

    public LocalDate getHireDate() {
        return hireDate;
    }

    public EmploymentStatus getEmploymentStatus() {
        return employmentStatus;
    }

    public void setEmploymentStatus(EmploymentStatus employmentStatus) {
        this.employmentStatus = employmentStatus;
    }

    public List<EmployeeSpecialty> getSpecialties() {
        return specialties;
    }

    public List<WorkSchedule> getSchedules() {
        return schedules;
    }
}
