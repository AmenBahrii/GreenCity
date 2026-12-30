package tn.esprit.greencity.operations.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static tn.esprit.greencity.operations.security.TestTokens.admin;
import static tn.esprit.greencity.operations.security.TestTokens.employee;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import tn.esprit.greencity.operations.FakeServices;
import tn.esprit.greencity.operations.messaging.OutboxEvent;
import tn.esprit.greencity.operations.messaging.OutboxEventRepository;
import tn.esprit.greencity.operations.repository.TaskRepository;

/** Tasks without a complaint, recorded work, and tasks that change hands or are cancelled. */
@SpringBootTest
@AutoConfigureMockMvc
class PlannedTaskTest {

    private static final FakeServices OTHERS = new FakeServices();
    private static final RequestPostProcessor ADMIN = admin("admin-1", 1L);
    private static final RequestPostProcessor WORKER = employee("worker-sub");
    private static final String TRUCK = "{\"resourceType\":\"VEHICLE\",\"resourceId\":9,\"quantity\":1}";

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
    private CircuitBreakerRegistry circuitBreakers;

    private Long taskId;

    @BeforeEach
    void setUp() throws Exception {
        tasks.deleteAll();
        outbox.deleteAll();
        circuitBreakers.getAllCircuitBreakers().forEach(CircuitBreaker::reset);
        OTHERS.reset();
        String ali = "{\"id\":5,\"firstName\":\"Ali\",\"lastName\":\"T\",\"cityId\":1,\"employmentStatus\":\"ACTIVE\"}";
        OTHERS.answer("/api/v1/employees/5", 200, ali);
        OTHERS.answer("/api/v1/employees/me", 200, ali);
        OTHERS.answer("/api/v1/reservations", 201, "[]");
        String answer = create(ADMIN, "2040-01-01T10:00").andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        taskId = objectMapper.readTree(answer).get("id").asLong();
    }

    private ResultActions create(RequestPostProcessor user, String deadline) throws Exception {
        return send(post("/api/v1/tasks"), user, """
                {"title":"Empty the bins","description":"Before the market","operationType":"WASTE_COLLECTION",
                 "priority":"LOW","deadline":"%s"}""".formatted(deadline));
    }

    private ResultActions send(MockHttpServletRequestBuilder request, RequestPostProcessor user, String body)
            throws Exception {
        return mockMvc.perform(request.with(user).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private ResultActions assign(String... resources) throws Exception {
        return send(post("/api/v1/tasks/{id}/assign", taskId), ADMIN, """
                {"employeeId":5,"startDate":"2027-01-04T08:00","deadline":"2040-01-04T12:00","resources":[%s]}"""
                .formatted(String.join(",", resources)));
    }

    private ResultActions put(String action, RequestPostProcessor user, String body) throws Exception {
        return send(MockMvcRequestBuilders.put("/api/v1/tasks/{id}/" + action, taskId), user, body);
    }

    private ResultActions start() throws Exception {
        return send(patch("/api/v1/tasks/{id}/status", taskId), WORKER, "{\"status\":\"IN_PROGRESS\"}");
    }

    private JsonNode lastEvent(String type) throws Exception {
        List<OutboxEvent> events = outbox.findAll();
        JsonNode event = objectMapper.readTree(events.get(events.size() - 1).getBody());
        assertThat(event.get("eventType").asText()).isEqualTo(type);
        return event.get("payload");
    }

    @Test
    void onlyAnAdministratorPlansFutureWork() throws Exception {
        create(WORKER, "2040-01-01T10:00").andExpect(status().isForbidden());
        create(ADMIN, "2020-01-01T10:00").andExpect(status().isBadRequest());
        create(ADMIN, "2040-01-01T10:00").andExpect(jsonPath("$.complaintId").isEmpty())
                .andExpect(jsonPath("$.cityId").value(1));
        assertThat(tasks.count()).isEqualTo(2);
    }

    @Test
    void recordedWorkIsAnnouncedWhenTheTaskIsCompleted() throws Exception {
        String work = "{\"operationType\":\"WASTE_COLLECTION\",\"quantity\":120.5,\"unit\":\"kg\",\"materialsUsed\":\"Bags\"}";
        assign().andExpect(status().isOk());
        send(post("/api/v1/tasks/{id}/operations", taskId), WORKER, work).andExpect(status().isConflict());
        start().andExpect(status().isOk());
        send(post("/api/v1/tasks/{id}/operations", taskId), ADMIN, work).andExpect(status().isForbidden());
        send(post("/api/v1/tasks/{id}/operations", taskId), WORKER, work.replace("120.5", "0")).andExpect(status().isBadRequest());
        send(post("/api/v1/tasks/{id}/operations", taskId), WORKER, work).andExpect(status().isCreated())
                .andExpect(jsonPath("$.operations[0].quantity").value(120.5));

        mockMvc.perform(multipart("/api/v1/tasks/{id}/evidence", taskId)
                .file(new MockMultipartFile("file", "a.jpg", "image/jpeg", new byte[] {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 1}))
                .param("evidenceType", "AFTER_PHOTO").with(WORKER)).andExpect(status().isCreated());
        send(patch("/api/v1/tasks/{id}/status", taskId), WORKER, "{\"status\":\"PENDING_VERIFICATION\"}").andExpect(status().isOk());
        put("verify", ADMIN, "{\"approved\":true}").andExpect(jsonPath("$.status").value("COMPLETED"));

        JsonNode payload = lastEvent("TaskCompleted");
        assertThat(payload.get("complaintId").isNull()).isTrue();
        assertThat(payload.get("cityId").asLong()).isEqualTo(1);
        assertThat(payload.get("onTime").asBoolean()).isTrue();
        assertThat(payload.at("/operations/0/quantity").asDouble()).isEqualTo(120.5);
        put("cancel", ADMIN, "{\"reason\":\"Too late\"}").andExpect(status().isConflict());
    }

    @Test
    void taskChangesHands() throws Exception {
        assign(TRUCK).andExpect(status().isOk());
        start().andExpect(status().isOk());
        put("unassign", WORKER, "{\"reason\":\"Sick\"}").andExpect(status().isForbidden());
        put("unassign", ADMIN, "{\"reason\":\" \"}").andExpect(status().isBadRequest());
        put("unassign", ADMIN, "{\"reason\":\"Sick\"}").andExpect(jsonPath("$.status").value("PENDING_ASSIGNMENT"))
                .andExpect(jsonPath("$.assignment").isEmpty())
                .andExpect(jsonPath("$.resources", hasSize(1)));
        put("unassign", ADMIN, "{\"reason\":\"Sick\"}").andExpect(status().isConflict());
        mockMvc.perform(get("/api/v1/tasks/{id}", taskId).with(WORKER)).andExpect(status().isForbidden());

        // The next employee needs no truck, so MS4 is asked to give it back
        int calls = OTHERS.tokens.size();
        assign().andExpect(jsonPath("$.status").value("ASSIGNED")).andExpect(jsonPath("$.resources", hasSize(0)));
        assertThat(OTHERS.tokens).hasSize(calls + 2);
    }

    @Test
    void cancelledTaskIsAnnouncedWithItsReason() throws Exception {
        put("cancel", admin("admin-2", 2L), "{\"reason\":\"Duplicate\"}").andExpect(status().isForbidden());
        put("cancel", ADMIN, "{\"reason\":\"Duplicate\"}").andExpect(jsonPath("$.status").value("CANCELLED"));
        assertThat(lastEvent("TaskCancelled").get("reason").asText()).isEqualTo("Duplicate");
        put("cancel", ADMIN, "{\"reason\":\"Duplicate\"}").andExpect(status().isConflict());
        assign().andExpect(status().isConflict());
    }
}
