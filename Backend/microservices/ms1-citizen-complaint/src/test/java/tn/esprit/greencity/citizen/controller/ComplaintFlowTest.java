package tn.esprit.greencity.citizen.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static tn.esprit.greencity.citizen.security.TestTokens.admin;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import tn.esprit.greencity.citizen.FakeServices;
import tn.esprit.greencity.citizen.entity.City;
import tn.esprit.greencity.citizen.entity.Complaint;
import tn.esprit.greencity.citizen.entity.ComplaintStatus;
import tn.esprit.greencity.citizen.entity.ProblemCategory;
import tn.esprit.greencity.citizen.messaging.DomainEvent;
import tn.esprit.greencity.citizen.messaging.OutboxEventRepository;
import tn.esprit.greencity.citizen.messaging.TaskEventListener;
import tn.esprit.greencity.citizen.repository.CitizenProfileRepository;
import tn.esprit.greencity.citizen.repository.CityRepository;
import tn.esprit.greencity.citizen.repository.ComplaintRepository;
import tn.esprit.greencity.citizen.repository.ComplaintStatusHistoryRepository;

/** What MS1 exchanges with MS5 (recommendation) and MS3 (events). */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ComplaintFlowTest {

    private static final FakeServices MS5 = new FakeServices();
    private static final String RECOMMEND = "/api/v1/recommendations/employees";

    @DynamicPropertySource
    static void ms5(DynamicPropertyRegistry registry) {
        registry.add("spring.cloud.discovery.client.simple.instances.ms5-ai-recommendation[0].uri", MS5::url);
    }

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private ComplaintRepository complaints;
    @Autowired
    private ComplaintStatusHistoryRepository history;
    @Autowired
    private CitizenProfileRepository profiles;
    @Autowired
    private CityRepository cities;
    @Autowired
    private OutboxEventRepository outbox;
    @Autowired
    private TaskEventListener listener;
    @Autowired
    private CircuitBreakerRegistry circuitBreakers;

    private Long cityId;
    private Long complaintId;

    @BeforeEach
    void setUp() {
        MS5.reset();
        circuitBreakers.getAllCircuitBreakers().forEach(CircuitBreaker::reset);
        outbox.deleteAll();
        complaints.deleteAll();
        profiles.deleteAll();
        cities.deleteAll();
        City city = cities.save(new City("Tunis", "Tunis", "Addr", "1000", true));
        cityId = city.getId();
        complaintId = saveComplaint(city);
    }

    private Long saveComplaint(City city) {
        Complaint complaint = new Complaint();
        complaint.setCitizenKeycloakId("citizen-a");
        complaint.setCity(city);
        complaint.setCategory(ProblemCategory.OVERFLOWING_BIN);
        complaint.setTitle("Full bin");
        complaint.setDescription("Needs emptying");
        complaint.setLatitude(36.8);
        complaint.setLongitude(10.18);
        complaint.setCreatedAt(LocalDateTime.now());
        return complaints.save(complaint).getId();
    }

    private ResultActions validate() throws Exception {
        return mockMvc.perform(put("/api/v1/complaints/{id}/validate", complaintId).with(admin("admin-1", cityId)));
    }

    private void receive(String eventId, String type) throws Exception {
        DomainEvent event = new DomainEvent(eventId, type, Instant.now(),
                objectMapper.valueToTree(Map.of("complaintId", complaintId, "changedBy", "someone")));
        listener.receive(new Message(objectMapper.writeValueAsString(event).getBytes(StandardCharsets.UTF_8)));
    }

    private void expectStatus(ComplaintStatus status) {
        assertThat(complaints.findById(complaintId).orElseThrow().getStatus()).isEqualTo(status);
    }

    @Test
    void validationAnnouncesTheComplaintAndReturnsTheRecommendation() throws Exception {
        MS5.answer(RECOMMEND, 200, """
                {"recommendationId":"r1","complaintId":1,"algorithmVersion":"v1","workloadUnavailable":false,
                 "warning":null,"candidates":[{"employeeId":5,"employeeName":"Ali T","rank":1,"totalScore":90.5,
                 "specialtyScore":100,"availabilityScore":100,"workloadScore":80,"overtimeScore":70,
                 "deadlineScore":100,"explanation":"Best match","newField":1}]}""");

        validate().andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("VALIDATED"))
                .andExpect(jsonPath("$.recommendationFallback").value(false))
                .andExpect(jsonPath("$.recommendation.candidates", hasSize(1)))
                .andExpect(jsonPath("$.recommendation.candidates[0].employeeName").value("Ali T"));

        assertThat(MS5.tokens).containsExactly("Bearer token");
        assertThat(outbox.findAll()).singleElement().satisfies(sent -> {
            assertThat(sent.getRoutingKey()).isEqualTo("complaint.validated");
            JsonNode event = objectMapper.readTree(sent.getBody());
            assertThat(event.at("/eventType").asText()).isEqualTo("ComplaintValidated");
            assertThat(event.at("/payload/complaintId").asLong()).isEqualTo(complaintId);
            assertThat(event.at("/payload/cityId").asLong()).isEqualTo(cityId);
            assertThat(event.at("/payload/category").asText()).isEqualTo("OVERFLOWING_BIN");
        });
    }

    @Test
    void validationSucceedsWithoutTheRecommendationService() throws Exception {
        for (int answer : new int[] {500, 503, 403}) {
            MS5.answer(RECOMMEND, answer, "{\"detail\":\"no\"}");
            Complaint complaint = complaints.findById(complaintId).orElseThrow();
            complaint.setStatus(ComplaintStatus.SUBMITTED);
            history.deleteAll();
            complaints.save(complaint);

            validate().andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value("VALIDATED"))
                    .andExpect(jsonPath("$.recommendationFallback").value(true))
                    .andExpect(jsonPath("$.recommendation").isEmpty());
        }
        assertThat(outbox.count()).isEqualTo(3);
    }

    @Test
    void refusedValidationAnnouncesNothing() throws Exception {
        mockMvc.perform(put("/api/v1/complaints/{id}/validate", complaintId).with(admin("admin-2", cityId + 1)))
                .andExpect(status().isForbidden());
        assertThat(outbox.count()).isZero();
        assertThat(MS5.tokens).isEmpty();
    }

    @Test
    void complaintFollowsTheTaskOnceAndNeverGoesBack() throws Exception {
        validate().andExpect(status().isOk());

        receive("e1-" + complaintId, "TaskAssigned");
        expectStatus(ComplaintStatus.ASSIGNED);
        receive("e2-" + complaintId, "TaskStarted");
        expectStatus(ComplaintStatus.IN_PROGRESS);
        receive("e1-" + complaintId, "TaskAssigned");
        receive("e3-" + complaintId, "TaskAssigned");
        expectStatus(ComplaintStatus.IN_PROGRESS);
        receive("e4-" + complaintId, "TaskCompleted");
        expectStatus(ComplaintStatus.RESOLVED);

        assertThat(history.count()).isEqualTo(4);
    }

    @Test
    void reviewIsOptionalAndHappensOnce() throws Exception {
        mockMvc.perform(put("/api/v1/complaints/{id}/review", complaintId).with(admin("admin-2", cityId + 1)))
                .andExpect(status().isForbidden());
        mockMvc.perform(put("/api/v1/complaints/{id}/review", complaintId).with(admin("admin-1", cityId)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("UNDER_REVIEW"));
        mockMvc.perform(put("/api/v1/complaints/{id}/review", complaintId).with(admin("admin-1", cityId)))
                .andExpect(status().isConflict());
        validate().andExpect(status().isOk());
    }

    @Test
    void cancelledTaskClosesTheComplaintWithTheReason() throws Exception {
        validate().andExpect(status().isOk());
        DomainEvent event = new DomainEvent("cancel-" + complaintId, "TaskCancelled", Instant.now(), objectMapper.valueToTree(
                Map.of("complaintId", complaintId, "changedBy", "admin-1", "reason", "Private land")));
        listener.receive(new Message(objectMapper.writeValueAsString(event).getBytes(StandardCharsets.UTF_8)));
        expectStatus(ComplaintStatus.REJECTED);
        receive("late-" + complaintId, "TaskAssigned");
        expectStatus(ComplaintStatus.REJECTED);
        assertThat(history.findAll()).anyMatch(h -> "The work was cancelled: Private land".equals(h.getComment()));
    }

    @Test
    void taskWithoutComplaintIsIgnored() throws Exception {
        listener.receive(new Message(("{\"eventId\":\"none-%d\",\"eventType\":\"TaskAssigned\",\"occurredAt\":\"2027-01-01T00:00:00Z\","
                + "\"payload\":{\"complaintId\":null,\"changedBy\":\"a\"}}").formatted(complaintId).getBytes(StandardCharsets.UTF_8)));
        expectStatus(ComplaintStatus.SUBMITTED);
    }
}
