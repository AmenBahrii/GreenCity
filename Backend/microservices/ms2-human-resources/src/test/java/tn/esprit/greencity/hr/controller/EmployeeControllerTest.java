package tn.esprit.greencity.hr.controller;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static tn.esprit.greencity.hr.security.TestTokens.admin;
import static tn.esprit.greencity.hr.security.TestTokens.citizen;
import static tn.esprit.greencity.hr.security.TestTokens.employee;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import tn.esprit.greencity.hr.entity.Employee;
import tn.esprit.greencity.hr.entity.ExperienceLevel;
import tn.esprit.greencity.hr.entity.LeaveRequest;
import tn.esprit.greencity.hr.entity.LeaveStatus;
import tn.esprit.greencity.hr.entity.OvertimeRecord;
import tn.esprit.greencity.hr.entity.Specialty;
import tn.esprit.greencity.hr.repository.EmployeeRepository;
import tn.esprit.greencity.hr.repository.LeaveRequestRepository;
import tn.esprit.greencity.hr.repository.OvertimeRecordRepository;
import tn.esprit.greencity.hr.repository.SpecialtyRepository;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class EmployeeControllerTest {

    /** A Monday. */
    private static final LocalDate MONDAY = LocalDate.of(2027, 1, 4);

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private EmployeeRepository employees;
    @Autowired
    private SpecialtyRepository specialties;
    @Autowired
    private LeaveRequestRepository leaves;
    @Autowired
    private OvertimeRecordRepository overtime;

    private Specialty waste;

    @BeforeEach
    void setUp() {
        leaves.deleteAll();
        overtime.deleteAll();
        employees.deleteAll();
        specialties.deleteAll();
        waste = specialties.save(new Specialty("Waste collection", null));
    }

    private Employee save(String name, long cityId, DayOfWeek... days) {
        Employee employee = new Employee(name, "Test", name + "@city.tn", null, cityId, LocalDate.of(2024, 1, 1));
        for (DayOfWeek day : days) {
            employee.addSchedule(day, LocalTime.of(8, 0), LocalTime.of(16, 0), 60);
        }
        return employees.save(employee);
    }

    private static RequestPostProcessor employeeWithEmail(String userId, String email, boolean verified) {
        return jwt().jwt(token -> token.subject(userId)
                .claim("realm_access", Map.of("roles", List.of("EMPLOYEE")))
                .claim("email", email)
                .claim("email_verified", verified));
    }

    @Test
    void adminRegistersAnEmployeeInTheirOwnCityOnly() throws Exception {
        String body = """
                {"firstName":"Ali","lastName":"Test","email":"ali@city.tn","hireDate":"2024-01-01"}""";

        mockMvc.perform(post("/api/v1/employees").with(admin("a", 1L))
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.cityId").value(1))
                .andExpect(jsonPath("$.employmentStatus").value("ACTIVE"));
        mockMvc.perform(post("/api/v1/employees").with(admin("b", 2L))
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isConflict());

        Long id = employees.findAll().get(0).getId();
        mockMvc.perform(get("/api/v1/employees/{id}", id).with(admin("a", 1L))).andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/employees/{id}", id).with(admin("b", 2L))).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/employees").with(admin("b", 2L))).andExpect(jsonPath("$", hasSize(0)));
        mockMvc.perform(get("/api/v1/employees").with(employee("e"))).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/employees").with(citizen("c"))).andExpect(status().isForbidden());
    }

    @Test
    void addsSpecialtyAndWorkingHoursOnce() throws Exception {
        Long id = save("ali", 1).getId();
        String skill = "{\"specialtyId\":%d,\"experienceLevel\":\"SENIOR\",\"certified\":true}".formatted(waste.getId());
        String shift = "{\"workingDay\":\"MONDAY\",\"startTime\":\"08:00\",\"endTime\":\"16:00\",\"breakDuration\":60}";

        for (String[] call : new String[][] {{"specialties", skill}, {"schedules", shift}}) {
            mockMvc.perform(post("/api/v1/employees/{id}/" + call[0], id).with(admin("a", 1L))
                            .contentType(MediaType.APPLICATION_JSON).content(call[1]))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$." + call[0], hasSize(1)));
            mockMvc.perform(post("/api/v1/employees/{id}/" + call[0], id).with(admin("a", 1L))
                            .contentType(MediaType.APPLICATION_JSON).content(call[1]))
                    .andExpect(status().isConflict());
        }
        mockMvc.perform(post("/api/v1/employees/{id}/schedules", id).with(admin("a", 1L))
                        .contentType(MediaType.APPLICATION_JSON).content(shift.replace("16:00", "07:00")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void availabilityFollowsScheduleLeaveStatusAndCity() throws Exception {
        Employee monday = save("monday", 1, DayOfWeek.MONDAY);
        overtime.save(new OvertimeRecord(monday, MONDAY.minusDays(3), 4, null, true));
        overtime.save(new OvertimeRecord(monday, MONDAY.minusDays(3), 9, null, false));
        Employee onLeave = save("onleave", 1, DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY);
        LeaveRequest leave = new LeaveRequest(onLeave, MONDAY, MONDAY.plusDays(1), null);
        leave.decide(LeaveStatus.APPROVED, "a");
        leaves.save(leave);
        save("noschedule", 1);
        save("othercity", 2, DayOfWeek.MONDAY);
        Employee suspended = save("suspended", 1, DayOfWeek.MONDAY);
        mockMvc.perform(patch("/api/v1/employees/{id}/status", suspended.getId()).with(admin("a", 1L))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"SUSPENDED\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/employees/availability").param("cityId", "1").param("date", MONDAY.toString())
                        .with(admin("a", 1L)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].firstName", contains("monday", "onleave")))
                .andExpect(jsonPath("$[*].availableOn", contains("2027-01-04", "2027-01-06")))
                .andExpect(jsonPath("$[0].overtimeHours").value(4.0));
        mockMvc.perform(get("/api/v1/employees/availability").param("cityId", "1").with(admin("b", 2L)))
                .andExpect(status().isForbidden());
    }

    @Test
    void availabilityCanBeFilteredBySpecialty() throws Exception {
        Employee skilled = save("skilled", 1, DayOfWeek.MONDAY);
        skilled.addSpecialty(waste, ExperienceLevel.SENIOR, true);
        save("unskilled", 1, DayOfWeek.MONDAY);
        employees.save(skilled);

        mockMvc.perform(get("/api/v1/employees/availability").param("cityId", "1")
                        .param("specialty", "waste collection").param("date", MONDAY.toString())
                        .with(admin("a", 1L)))
                .andExpect(jsonPath("$[*].firstName", contains("skilled")));
    }

    @Test
    void firstSignInLinksTheAccountThroughItsVerifiedEmail() throws Exception {
        save("ali", 1);

        mockMvc.perform(get("/api/v1/employees/me").with(employeeWithEmail("sub-1", "ali@city.tn", false)))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/employees/me").with(employeeWithEmail("sub-1", "ALI@city.tn", true)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accountLinked").value(true));
        // Linked for good: the email no longer matters, and nobody else can take the record over
        mockMvc.perform(get("/api/v1/employees/me").with(employee("sub-1"))).andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/employees/me").with(employeeWithEmail("sub-2", "ali@city.tn", true)))
                .andExpect(status().isNotFound());
    }
}
