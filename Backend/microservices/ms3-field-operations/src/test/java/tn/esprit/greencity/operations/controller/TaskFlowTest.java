package tn.esprit.greencity.operations.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static tn.esprit.greencity.operations.security.TestTokens.admin;
import static tn.esprit.greencity.operations.security.TestTokens.citizen;
import static tn.esprit.greencity.operations.security.TestTokens.employee;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import tn.esprit.greencity.operations.FakeServices;
import tn.esprit.greencity.operations.messaging.DomainEvent;
import tn.esprit.greencity.operations.messaging.EventListener;
import tn.esprit.greencity.operations.messaging.OutboxEvent;
import tn.esprit.greencity.operations.messaging.OutboxEventRepository;
import tn.esprit.greencity.operations.repository.TaskRepository;

@SpringBootTest
@AutoConfigureMockMvc
class TaskFlowTest {

    private static final FakeServices OTHERS = new FakeServices();
    private static final byte[] PHOTO = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 1, 2, 3};
    private static final String TRUCK = "{\"resourceType\":\"VEHICLE\",\"resourceId\":9,\"quantity\":1}";
    private static final RequestPostProcessor ADMIN = admin("admin-1", 1L);
    private static final RequestPostProcessor WORKER = employee("worker-sub");

    @DynamicPropertySource
    static void otherServices(DynamicPropertyRegistry registry) {
        for (String name : List.of("ms2-human-resources", "ms4-municipal-resources")) {
            registry.add("spring.cloud.discovery.client.simple.instances." + name + "[0].uri", OTHERS::url);
        }
    }

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private TaskRepository tasks;
    @Autowired
    private OutboxEventRepository outbox;
    @Autowired
    private EventListener listener;
    @Autowired
    private CircuitBreakerRegistry circuitBreakers;

    private Long taskId;

    @BeforeEach
    void setUp() throws Exception {
        tasks.deleteAll();
        outbox.deleteAll();
        circuitBreakers.getAllCircuitBreakers().forEach(CircuitBreaker::reset);
        OTHERS.reset();
        OTHERS.answer("/api/v1/employees/5", 200, employeeJson(5, 1, "ACTIVE"));
        OTHERS.answer("/api/v1/employees/me", 200, employeeJson(5, 1, "ACTIVE"));
        OTHERS.answer("/api/v1/reservations", 201, "[]");
        receiveComplaint(100);
        taskId = tasks.findAll().get(0).getId();
    }

    private static String employeeJson(long id, long cityId, String status) {
        return "{\"id\":%d,\"firstName\":\"Ali\",\"lastName\":\"T\",\"cityId\":%d,\"employmentStatus\":\"%s\",\"extra\":1}"
                .formatted(id, cityId, status);
    }

    private void receive(String eventId, String type, Object payload) throws Exception {
        DomainEvent event = new DomainEvent(eventId, type, Instant.now(), objectMapper.valueToTree(payload));
        listener.receive(new Message(objectMapper.writeValueAsString(event).getBytes(StandardCharsets.UTF_8)));
    }

    private void receiveComplaint(long complaintId) throws Exception {
        receive("event-" + Instant.now().toEpochMilli() + "-" + System.nanoTime(), "ComplaintValidated", Map.of(
                "complaintId", complaintId, "cityId", 1, "title", "Full bin", "description", "Needs emptying",
                "category", "OVERFLOWING_BIN", "priority", "HIGH", "latitude", 36.8, "longitude", 10.1,
                "validatedBy", "admin-1"));
    }

    private ResultActions send(org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder request,
            RequestPostProcessor user, String body) throws Exception {
        return mockMvc.perform(request.with(user).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private ResultActions assign(String... resources) throws Exception {
        return send(post("/api/v1/tasks/{id}/assign", taskId), ADMIN, plan("\"employeeId\":5,", resources));
    }

    private ResultActions retry(String... resources) throws Exception {
        return send(put("/api/v1/tasks/{id}/resources", taskId), ADMIN, plan("", resources));
    }

    private static String plan(String extra, String... resources) {
        return "{%s\"startDate\":\"2027-01-04T08:00\",\"deadline\":\"2027-01-04T12:00\",\"resources\":[%s]}"
                .formatted(extra, String.join(",", resources));
    }

    private ResultActions changeStatus(String status) throws Exception {
        return send(patch("/api/v1/tasks/{id}/status", taskId), WORKER, "{\"status\":\"" + status + "\"}");
    }

    private ResultActions upload(String type, byte[] content) throws Exception {
        return mockMvc.perform(multipart("/api/v1/tasks/{id}/evidence", taskId)
                .file(new MockMultipartFile("file", "photo.jpg", "image/jpeg", content))
                .param("evidenceType", type).with(WORKER));
    }

    private ResultActions expectTask(String status) throws Exception {
        return mockMvc.perform(get("/api/v1/tasks/{id}", taskId).with(ADMIN)).andExpect(jsonPath("$.status").value(status));
    }

    private List<String> sentEvents() {
        return outbox.findAll().stream().map(OutboxEvent::getRoutingKey).toList();
    }

    @Test
    void complaintBecomesOneTaskThatTheAdminFindsByComplaint() throws Exception {
        receiveComplaint(100);
        receiveComplaint(101);

        assertThat(tasks.count()).isEqualTo(2);
        mockMvc.perform(get("/api/v1/tasks").param("complaintId", "100").with(ADMIN))
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].operationType").value("WASTE_COLLECTION"))
                .andExpect(jsonPath("$.content[0].status").value("PENDING_ASSIGNMENT"));
        mockMvc.perform(get("/api/v1/tasks").with(admin("admin-2", 2L))).andExpect(jsonPath("$.content", hasSize(0)));
        mockMvc.perform(get("/api/v1/tasks/{id}", taskId).with(admin("admin-2", 2L))).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/tasks").with(citizen("c"))).andExpect(status().isForbidden());
    }

    @Test
    void wholeWorkFromAssignmentToVerification() throws Exception {
        assign(TRUCK).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ASSIGNED"))
                .andExpect(jsonPath("$.assignment.employeeId").value(5))
                .andExpect(jsonPath("$.resources", hasSize(1)));
        assertThat(OTHERS.tokens).hasSize(2).allMatch("Bearer token"::equals);
        assign().andExpect(status().isConflict());

        mockMvc.perform(get("/api/v1/tasks").with(WORKER)).andExpect(jsonPath("$.content", hasSize(1)));
        upload("BEFORE_PHOTO", PHOTO).andExpect(status().isConflict());
        changeStatus("PENDING_VERIFICATION").andExpect(status().isConflict());
        changeStatus("COMPLETED").andExpect(status().isBadRequest());
        changeStatus("IN_PROGRESS").andExpect(status().isOk());
        upload("BEFORE_PHOTO", PHOTO).andExpect(status().isCreated());
        changeStatus("PENDING_VERIFICATION").andExpect(status().isConflict());
        upload("AFTER_PHOTO", "not a photo".getBytes(StandardCharsets.UTF_8)).andExpect(status().isBadRequest());
        String answer = upload("AFTER_PHOTO", PHOTO).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        changeStatus("PENDING_VERIFICATION").andExpect(status().isOk());

        String fileUrl = objectMapper.readTree(answer).at("/evidence/1/fileUrl").asText();
        mockMvc.perform(get(fileUrl).with(ADMIN)).andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.IMAGE_JPEG)).andExpect(content().bytes(PHOTO));
        mockMvc.perform(get(fileUrl).with(admin("admin-2", 2L))).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/tasks/{id}/files/other.jpg", taskId).with(ADMIN)).andExpect(status().isNotFound());

        send(put("/api/v1/tasks/{id}/verify", taskId), WORKER, "{\"approved\":true}").andExpect(status().isForbidden());
        send(put("/api/v1/tasks/{id}/verify", taskId), ADMIN, "{\"approved\":false}").andExpect(status().isBadRequest());
        send(put("/api/v1/tasks/{id}/verify", taskId), ADMIN, "{\"approved\":false,\"comment\":\"Still dirty\"}")
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"));
        changeStatus("PENDING_VERIFICATION").andExpect(status().isOk());
        send(put("/api/v1/tasks/{id}/verify", taskId), ADMIN, "{\"approved\":true}")
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.assignment.status").value("COMPLETED"))
                .andExpect(jsonPath("$.history", hasSize(7)));

        assertThat(sentEvents()).containsExactly("task.assigned", "task.started", "task.completed");
    }

    @Test
    void hrDownRefusesTheAssignment() throws Exception {
        OTHERS.answer("/api/v1/employees/5", 500, "{}");

        assign(TRUCK).andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.message").value(containsString("MS2")));
        expectTask("PENDING_ASSIGNMENT");
        assertThat(sentEvents()).isEmpty();
    }

    @Test
    void inactiveOrForeignOrUnknownEmployeeIsRefused() throws Exception {
        OTHERS.answer("/api/v1/employees/5", 200, employeeJson(5, 1, "SUSPENDED"));
        assign().andExpect(status().isConflict());
        OTHERS.answer("/api/v1/employees/5", 200, employeeJson(5, 2, "ACTIVE"));
        assign().andExpect(status().isConflict());
        OTHERS.answer("/api/v1/employees/5", 404, "{\"message\":\"Employee not found with id: 5\"}");
        assign().andExpect(status().isNotFound()).andExpect(jsonPath("$.message").value("Employee not found with id: 5"));
    }

    @Test
    void takenResourceIsAnAnswerAndDoesNotOpenTheCircuit() throws Exception {
        OTHERS.answer("/api/v1/reservations", 409, "{\"message\":\"T1 is already reserved for this period\"}");
        for (int i = 0; i < 12; i++) {
            assign(TRUCK).andExpect(status().isConflict())
                    .andExpect(jsonPath("$.message").value("T1 is already reserved for this period"));
        }
        expectTask("PENDING_ASSIGNMENT");

        OTHERS.answer("/api/v1/reservations", 201, "[]");
        assign(TRUCK).andExpect(jsonPath("$.status").value("ASSIGNED"));
    }

    @Test
    void resourcesDownKeepsTheAssignmentUntilTheAdminRetries() throws Exception {
        OTHERS.answer("/api/v1/reservations", 500, "{}");
        assign(TRUCK).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PENDING_RESOURCES"))
                .andExpect(jsonPath("$.assignment.employeeId").value(5));
        assertThat(sentEvents()).containsExactly("task.assigned");
        changeStatus("IN_PROGRESS").andExpect(status().isConflict());
        retry(TRUCK).andExpect(status().isServiceUnavailable());
        expectTask("PENDING_RESOURCES");

        OTHERS.answer("/api/v1/reservations", 409, "{\"message\":\"taken\"}");
        retry(TRUCK).andExpect(status().isConflict());
        OTHERS.answer("/api/v1/reservations", 201, "[]");
        retry(TRUCK).andExpect(jsonPath("$.status").value("ASSIGNED"));
    }

    @Test
    void waitingTaskCanGoOnWithoutResources() throws Exception {
        OTHERS.answer("/api/v1/reservations", 500, "{}");
        assign(TRUCK).andExpect(jsonPath("$.status").value("PENDING_RESOURCES"));
        retry().andExpect(jsonPath("$.status").value("ASSIGNED")).andExpect(jsonPath("$.resources", hasSize(0)));
    }

    @Test
    void lateConfirmationFromResourcesReleasesTheWaitingTask() throws Exception {
        OTHERS.answer("/api/v1/reservations", 500, "{}");
        assign(TRUCK).andExpect(jsonPath("$.status").value("PENDING_RESOURCES"));

        receive("other-" + System.nanoTime(), "ResourceReserved", Map.of("taskId", taskId, "resources",
                List.of(Map.of("resourceType", "VEHICLE", "resourceId", 8, "quantity", 1))));
        expectTask("PENDING_RESOURCES");
        receive("same-" + System.nanoTime(), "ResourceReserved", Map.of("taskId", taskId, "resources",
                List.of(Map.of("resourceType", "VEHICLE", "resourceId", 9, "quantity", 1))));
        expectTask("ASSIGNED");
    }

    @Test
    void workloadCountsUnfinishedTasksOfTheCity() throws Exception {
        assign().andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/tasks/workload").with(ADMIN))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].employeeId").value(5))
                .andExpect(jsonPath("$[0].activeTasks").value(1));
        mockMvc.perform(get("/api/v1/tasks/workload").with(WORKER)).andExpect(status().isForbidden());
    }

    @Test
    void anotherEmployeeCannotSeeOrChangeTheTask() throws Exception {
        assign().andExpect(status().isOk());
        OTHERS.answer("/api/v1/employees/me", 200, employeeJson(6, 1, "ACTIVE"));
        RequestPostProcessor other = employee("other-sub");
        mockMvc.perform(get("/api/v1/tasks/{id}", taskId).with(other)).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/tasks").with(other)).andExpect(jsonPath("$.content", hasSize(0)));
        send(patch("/api/v1/tasks/{id}/status", taskId), other, "{\"status\":\"IN_PROGRESS\"}")
                .andExpect(status().isForbidden());
    }
}
