package tn.esprit.greencity.hr.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static tn.esprit.greencity.hr.security.TestTokens.admin;
import static tn.esprit.greencity.hr.security.TestTokens.employee;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneOffset;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import tn.esprit.greencity.hr.entity.Employee;
import tn.esprit.greencity.hr.repository.AttendanceRepository;
import tn.esprit.greencity.hr.repository.EmployeeRepository;
import tn.esprit.greencity.hr.repository.LeaveRequestRepository;
import tn.esprit.greencity.hr.repository.OvertimeRecordRepository;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class TimeAndLeaveTest {

    /** A Monday. */
    private static final LocalDate MONDAY = LocalDate.of(2030, 1, 7);
    private static final RequestPostProcessor ADMIN = admin("admin-1", 1L);
    private static final RequestPostProcessor ALI = employee("ali");
    private static final RequestPostProcessor MONA = employee("mona");

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private EmployeeRepository employees;
    @Autowired
    private AttendanceRepository attendances;
    @Autowired
    private LeaveRequestRepository leaves;
    @Autowired
    private OvertimeRecordRepository overtime;
    @MockBean
    private Clock clock;

    private Long ali;
    private Long mona;

    @BeforeEach
    void setUp() {
        attendances.deleteAll();
        leaves.deleteAll();
        overtime.deleteAll();
        employees.deleteAll();
        ali = save("ali");
        mona = save("mona");
        at(MONDAY, "08:00");
    }

    private Long save(String name) {
        Employee employee = new Employee(name, "T", name + "@city.tn", null, 1L, LocalDate.of(2024, 1, 1));
        employee.setKeycloakUserId(name);
        employee.addSchedule(DayOfWeek.MONDAY, LocalTime.of(8, 0), LocalTime.of(16, 0), 60);
        return employees.save(employee).getId();
    }

    private void at(LocalDate date, String time) {
        given(clock.getZone()).willReturn(ZoneOffset.UTC);
        given(clock.instant()).willReturn(date.atTime(LocalTime.parse(time)).toInstant(ZoneOffset.UTC));
    }

    private ResultActions check(String what, Long id, RequestPostProcessor user) throws Exception {
        return mockMvc.perform(post("/api/v1/employees/{id}/attendance/check-" + what, id).with(user));
    }

    private ResultActions send(MockHttpServletRequestBuilder request, RequestPostProcessor user, String body)
            throws Exception {
        return mockMvc.perform(request.with(user).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private ResultActions askLeave(String from, String to) throws Exception {
        return send(post("/api/v1/leaves"), ALI,
                "{\"startDate\":\"%s\",\"endDate\":\"%s\",\"reason\":\"Family\"}".formatted(from, to));
    }

    @Test
    void normalDayHasNoOvertime() throws Exception {
        at(MONDAY, "08:10");
        check("in", ali, ALI).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("PRESENT"));
        check("in", ali, ALI).andExpect(status().isConflict());
        at(MONDAY, "16:20");
        check("out", ali, ALI).andExpect(jsonPath("$.workedHours").value(7.17))
                .andExpect(jsonPath("$.overtimeHours").value(0.0));
        check("out", ali, ALI).andExpect(status().isConflict());
        assertThat(overtime.count()).isZero();
    }

    @Test
    void lateArrivalAndMissingCheckIn() throws Exception {
        check("out", ali, ALI).andExpect(status().isConflict());
        at(MONDAY, "08:11");
        check("in", ali, ALI).andExpect(jsonPath("$.status").value("LATE"));
        check("in", mona, ALI).andExpect(status().isForbidden());
        check("in", ali, ADMIN).andExpect(status().isForbidden());
    }

    @Test
    void overtimeCountsForTheRecommendationOnlyOnceApproved() throws Exception {
        check("in", ali, ALI).andExpect(status().isOk());
        at(MONDAY, "18:00");
        check("out", ali, ALI).andExpect(jsonPath("$.overtimeHours").value(2.0));
        Long id = overtime.findAll().get(0).getId();
        expectOvertime(0.0);

        send(put("/api/v1/overtime/{id}/decision", id), ALI, "{\"approved\":true}").andExpect(status().isForbidden());
        send(put("/api/v1/overtime/{id}/decision", id), admin("b", 2L), "{\"approved\":true}")
                .andExpect(status().isForbidden());
        send(put("/api/v1/overtime/{id}/decision", id), ADMIN, "{\"approved\":true}").andExpect(status().isNoContent());
        send(put("/api/v1/overtime/{id}/decision", id), ADMIN, "{\"approved\":false}").andExpect(status().isConflict());
        expectOvertime(2.0);
        mockMvc.perform(get("/api/v1/overtime").with(ALI)).andExpect(jsonPath("$[0].approved").value(true));
        mockMvc.perform(get("/api/v1/overtime").with(MONA)).andExpect(jsonPath("$", hasSize(0)));
    }

    private void expectOvertime(double hours) throws Exception {
        mockMvc.perform(get("/api/v1/employees/availability").param("cityId", "1").param("date", MONDAY.toString())
                        .with(ADMIN))
                .andExpect(jsonPath("$[?(@.employeeId == " + ali + ")].overtimeHours", contains(hours)));
    }

    @Test
    void refusedOvertimeIsRemoved() throws Exception {
        check("in", ali, ALI);
        at(MONDAY, "18:00");
        check("out", ali, ALI);
        send(put("/api/v1/overtime/{id}/decision", overtime.findAll().get(0).getId()), ADMIN, "{\"approved\":false}")
                .andExpect(status().isNoContent());
        assertThat(overtime.count()).isZero();
    }

    @Test
    void approvedLeaveRemovesTheEmployeeFromTheSuggestionsAndTheCheckIn() throws Exception {
        askLeave("2030-01-07", "2030-01-13").andExpect(status().isCreated()).andExpect(jsonPath("$.status").value("PENDING"));
        askLeave("2030-01-13", "2030-01-15").andExpect(status().isConflict());
        askLeave("2030-02-02", "2030-02-01").andExpect(status().isBadRequest());
        Long id = leaves.findAll().get(0).getId();
        send(put("/api/v1/leaves/{id}/decision", id), admin("b", 2L), "{\"approved\":true}").andExpect(status().isForbidden());
        send(put("/api/v1/leaves/{id}/decision", id), ADMIN, "{\"approved\":true}")
                .andExpect(jsonPath("$.status").value("APPROVED"));
        send(put("/api/v1/leaves/{id}/decision", id), ADMIN, "{\"approved\":false}").andExpect(status().isConflict());

        mockMvc.perform(get("/api/v1/employees/availability").param("cityId", "1").param("date", MONDAY.toString()).with(ADMIN))
                .andExpect(jsonPath("$[*].employeeId", contains(mona.intValue())));
        check("in", ali, ALI).andExpect(status().isConflict());
        // It has started, so it can no longer be cancelled
        mockMvc.perform(put("/api/v1/leaves/{id}/cancel", id).with(ALI)).andExpect(status().isConflict());
    }

    @Test
    void employeeCancelsTheirOwnRequestOnly() throws Exception {
        askLeave("2030-01-14", "2030-01-15").andExpect(status().isCreated());
        Long id = leaves.findAll().get(0).getId();
        mockMvc.perform(put("/api/v1/leaves/{id}/cancel", id).with(MONA)).andExpect(status().isForbidden());
        mockMvc.perform(put("/api/v1/leaves/{id}/cancel", id).with(ALI)).andExpect(jsonPath("$.status").value("CANCELLED"));
        askLeave("2030-01-14", "2030-01-15").andExpect(status().isCreated());
        mockMvc.perform(get("/api/v1/leaves").with(ADMIN)).andExpect(jsonPath("$", hasSize(2)));
        mockMvc.perform(get("/api/v1/leaves").with(MONA)).andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void theDayShowsAbsenceOnlyWhenTheHoursAreOver() throws Exception {
        check("in", ali, ALI);
        expectDay("PRESENT", null);
        at(MONDAY, "16:01");
        expectDay("PRESENT", "ABSENT");
        mockMvc.perform(get("/api/v1/employees/attendance").with(ALI)).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/employees/{id}/attendance", ali).with(ALI)).andExpect(jsonPath("$", hasSize(1)));
        mockMvc.perform(get("/api/v1/employees/{id}/attendance", ali).with(MONA)).andExpect(status().isForbidden());
    }

    private void expectDay(String aliStatus, String monaStatus) throws Exception {
        mockMvc.perform(get("/api/v1/employees/attendance").with(ADMIN))
                .andExpect(jsonPath("$[*].status", contains(aliStatus, monaStatus)));
    }
}
