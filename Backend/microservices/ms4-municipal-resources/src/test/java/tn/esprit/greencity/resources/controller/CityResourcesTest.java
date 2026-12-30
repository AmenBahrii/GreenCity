package tn.esprit.greencity.resources.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static tn.esprit.greencity.resources.security.TestTokens.admin;
import static tn.esprit.greencity.resources.security.TestTokens.citizen;
import static tn.esprit.greencity.resources.security.TestTokens.employee;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import tn.esprit.greencity.resources.FakeServices;
import tn.esprit.greencity.resources.entity.ReservationStatus;
import tn.esprit.greencity.resources.entity.ResourceStatus;
import tn.esprit.greencity.resources.entity.StockItem;
import tn.esprit.greencity.resources.entity.Vehicle;
import tn.esprit.greencity.resources.entity.VehicleType;
import tn.esprit.greencity.resources.messaging.DomainEvent;
import tn.esprit.greencity.resources.messaging.TaskEventListener;
import tn.esprit.greencity.resources.repository.BinRepository;
import tn.esprit.greencity.resources.repository.IndicatorRepository;
import tn.esprit.greencity.resources.repository.MaintenanceRepository;
import tn.esprit.greencity.resources.repository.ReservationRepository;
import tn.esprit.greencity.resources.repository.StockItemRepository;
import tn.esprit.greencity.resources.repository.StockMovementRepository;
import tn.esprit.greencity.resources.repository.VehicleRepository;

/** Bins, stock, maintenance and indicators. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CityResourcesTest {

    private static final FakeServices MS3 = new FakeServices();
    private static final RequestPostProcessor ADMIN = admin("a", 1L);
    private static final RequestPostProcessor OTHER_ADMIN = admin("b", 2L);
    private static final RequestPostProcessor WORKER = employee("e");

    @DynamicPropertySource
    static void ms3(DynamicPropertyRegistry registry) {
        registry.add("spring.cloud.discovery.client.simple.instances.ms3-field-operations[0].uri", MS3::url);
    }

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private BinRepository bins;
    @Autowired
    private StockItemRepository stock;
    @Autowired
    private StockMovementRepository movements;
    @Autowired
    private VehicleRepository vehicles;
    @Autowired
    private ReservationRepository reservations;
    @Autowired
    private MaintenanceRepository maintenances;
    @Autowired
    private IndicatorRepository indicators;
    @Autowired
    private TaskEventListener listener;
    @Autowired
    private CircuitBreakerRegistry circuitBreakers;

    private Long bags;
    private Long truck;

    @BeforeEach
    void setUp() {
        MS3.reset();
        circuitBreakers.getAllCircuitBreakers().forEach(CircuitBreaker::reset);
        movements.deleteAll();
        stock.deleteAll();
        bins.deleteAll();
        maintenances.deleteAll();
        reservations.deleteAll();
        vehicles.deleteAll();
        indicators.deleteAll();
        bags = stock.save(new StockItem("Bags", null, 10, 5, "rolls", 1L)).getId();
        truck = vehicles.save(new Vehicle("T1", VehicleType.TRUCK, "Iveco", "Daily", 1000, 1L)).getId();
        MS3.answer("/api/v1/tasks/7", 200, "{\"id\":7,\"cityId\":1,\"status\":\"IN_PROGRESS\",\"title\":\"x\"}");
    }

    private ResultActions send(MockHttpServletRequestBuilder request, RequestPostProcessor user, String body)
            throws Exception {
        return mockMvc.perform(request.with(user).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private ResultActions move(RequestPostProcessor user, String type, int quantity, Long task) throws Exception {
        return send(post("/api/v1/stock/{id}/movements", bags), user,
                "{\"movementType\":\"%s\",\"quantity\":%d,\"taskId\":%s}".formatted(type, quantity, task));
    }

    private ResultActions maintenance(Long id, String status) throws Exception {
        return send(patch("/api/v1/maintenance/{id}", id), ADMIN, "{\"status\":\"%s\",\"cost\":120.5}".formatted(status));
    }

    private Long planMaintenance() throws Exception {
        String answer = send(post("/api/v1/maintenance"), ADMIN, """
                {"resourceType":"VEHICLE","resourceId":%d,"description":"Brakes","maintenanceDate":"2027-01-05"}"""
                .formatted(truck)).andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(answer).get("id").asLong();
    }

    private void receive(String id, String type, Map<String, Object> payload) throws Exception {
        DomainEvent event = new DomainEvent(id, type, Instant.now(), objectMapper.valueToTree(payload));
        listener.receive(new Message(objectMapper.writeValueAsString(event).getBytes(StandardCharsets.UTF_8)));
    }

    @Test
    void administratorMovesStockButNeverBelowZero() throws Exception {
        move(ADMIN, "OUT", 6, null).andExpect(status().isCreated())
                .andExpect(jsonPath("$.quantityAvailable").value(4)).andExpect(jsonPath("$.low").value(true));
        move(ADMIN, "OUT", 5, null).andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Only 4 rolls of Bags left"));
        move(ADMIN, "IN", 20, null).andExpect(jsonPath("$.quantityAvailable").value(24));
        move(ADMIN, "IN", 0, null).andExpect(status().isBadRequest());
        move(OTHER_ADMIN, "OUT", 1, null).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/stock/{id}/movements", bags).with(ADMIN)).andExpect(jsonPath("$", hasSize(2)));
        mockMvc.perform(get("/api/v1/stock/{id}/movements", bags).with(WORKER)).andExpect(status().isForbidden());
        assertThat(MS3.tokens).isEmpty();
    }

    @Test
    void newStockItemStartsWithItsFirstMovement() throws Exception {
        String body = "{\"name\":\"Gloves\",\"quantityAvailable\":30,\"minimumQuantity\":10,\"unit\":\"pairs\"}";
        send(post("/api/v1/stock"), ADMIN, body).andExpect(status().isCreated());
        send(post("/api/v1/stock"), ADMIN, body).andExpect(status().isConflict());
        send(post("/api/v1/stock"), OTHER_ADMIN, body).andExpect(status().isCreated());
        assertThat(movements.count()).isEqualTo(2);
    }

    @Test
    void employeeTakesMaterialForTheirRunningTaskOnly() throws Exception {
        move(WORKER, "OUT", 3, 7L).andExpect(status().isCreated()).andExpect(jsonPath("$.quantityAvailable").value(7));
        assertThat(MS3.tokens).containsExactly("Bearer token");
        assertThat(movements.findAll().get(0).getTaskId()).isEqualTo(7);
        move(WORKER, "IN", 3, 7L).andExpect(status().isForbidden());
        move(WORKER, "OUT", 3, null).andExpect(status().isBadRequest());

        MS3.answer("/api/v1/tasks/7", 403, "{\"message\":\"Access denied: not your task\"}");
        move(WORKER, "OUT", 3, 7L).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("Access denied: not your task"));
        MS3.answer("/api/v1/tasks/7", 200, "{\"id\":7,\"cityId\":1,\"status\":\"ASSIGNED\"}");
        move(WORKER, "OUT", 3, 7L).andExpect(status().isConflict());
        MS3.answer("/api/v1/tasks/7", 200, "{\"id\":7,\"cityId\":2,\"status\":\"IN_PROGRESS\"}");
        move(WORKER, "OUT", 3, 7L).andExpect(status().isForbidden());
        MS3.answer("/api/v1/tasks/7", 500, "{}");
        move(WORKER, "OUT", 3, 7L).andExpect(status().isServiceUnavailable());
        assertThat(stock.findById(bags).orElseThrow().getQuantityAvailable()).isEqualTo(7);
    }

    @Test
    void employeeSeesTheStockAndTheReservationsOfTheirTask() throws Exception {
        reserveTruck(7, "2027-01-04");
        mockMvc.perform(get("/api/v1/stock").param("taskId", "7").with(WORKER)).andExpect(jsonPath("$", hasSize(1)));
        mockMvc.perform(get("/api/v1/stock").with(WORKER)).andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/v1/stock").with(citizen("c"))).andExpect(status().isForbidden());
        for (RequestPostProcessor user : List.of(WORKER, ADMIN)) {
            mockMvc.perform(get("/api/v1/reservations").param("taskId", "7").with(user))
                    .andExpect(jsonPath("$[0].label").value("Iveco Daily (T1)"));
        }
    }

    private void reserveTruck(long task, String day) throws Exception {
        send(post("/api/v1/reservations"), ADMIN, """
                {"taskId":%d,"startDate":"%sT00:00","endDate":"%sT23:59",
                 "resources":[{"resourceType":"VEHICLE","resourceId":%d,"quantity":1}]}""".formatted(task, day, day, truck))
                .andExpect(status().isCreated());
    }

    @Test
    void emptyReservationGivesTheFormerResourcesBack() throws Exception {
        reserveTruck(7, "2027-01-04");
        send(post("/api/v1/reservations"), ADMIN,
                "{\"taskId\":7,\"startDate\":\"2027-01-04T08:00\",\"endDate\":\"2027-01-04T09:00\",\"resources\":[]}")
                .andExpect(status().isCreated());
        reserveTruck(8, "2027-01-04");
    }

    @Test
    void maintenanceTakesTheVehicleOutOfUseAndBack() throws Exception {
        Long id = planMaintenance();
        Long second = planMaintenance();
        maintenance(id, "COMPLETED").andExpect(status().isConflict());
        maintenance(id, "IN_PROGRESS").andExpect(status().isOk()).andExpect(jsonPath("$.resourceLabel").value("T1"));
        expectTruck(ResourceStatus.MAINTENANCE);
        maintenance(second, "IN_PROGRESS").andExpect(status().isConflict());
        maintenance(second, "CANCELLED").andExpect(status().isOk());
        expectTruck(ResourceStatus.MAINTENANCE);
        maintenance(id, "COMPLETED").andExpect(jsonPath("$.cost").value(120.5));
        expectTruck(ResourceStatus.AVAILABLE);
        maintenance(id, "IN_PROGRESS").andExpect(status().isConflict());

        mockMvc.perform(get("/api/v1/maintenance").with(ADMIN)).andExpect(jsonPath("$", hasSize(2)));
        mockMvc.perform(get("/api/v1/maintenance").with(OTHER_ADMIN)).andExpect(jsonPath("$", hasSize(0)));
        mockMvc.perform(get("/api/v1/maintenance").with(WORKER)).andExpect(status().isForbidden());
    }

    private void expectTruck(ResourceStatus status) {
        assertThat(vehicles.findById(truck).orElseThrow().getStatus()).isEqualTo(status);
    }

    @Test
    void vehicleReservedNowCannotGoToMaintenance() throws Exception {
        reserveTruck(7, LocalDate.now().toString());
        maintenance(planMaintenance(), "IN_PROGRESS").andExpect(status().isConflict());
    }

    @Test
    void binsAreListedFullestFirstAndFeedTheIndicator() throws Exception {
        for (String reference : List.of("B1", "B2")) {
            send(post("/api/v1/bins"), ADMIN, """
                    {"reference":"%s","latitude":36.8,"longitude":10.1,"capacity":240}""".formatted(reference))
                    .andExpect(status().isCreated());
        }
        send(post("/api/v1/bins"), OTHER_ADMIN, "{\"reference\":\"b1\",\"latitude\":36.8,\"longitude\":10.1,\"capacity\":240}")
                .andExpect(status().isConflict());
        Long second = bins.findAll().get(1).getId();
        String full = "{\"fillLevel\":91,\"condition\":\"DAMAGED\"}";
        send(patch("/api/v1/bins/{id}/telemetry", second), ADMIN, full).andExpect(jsonPath("$.condition").value("DAMAGED"));
        send(patch("/api/v1/bins/{id}/telemetry", second), ADMIN, "{\"fillLevel\":101}").andExpect(status().isBadRequest());
        send(patch("/api/v1/bins/{id}/telemetry", second), OTHER_ADMIN, full).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/bins").with(ADMIN)).andExpect(jsonPath("$[*].reference", contains("B2", "B1")));
        mockMvc.perform(get("/api/v1/indicators").with(ADMIN))
                .andExpect(jsonPath("$[0].indicatorType").value("AVERAGE_BIN_FILL"))
                .andExpect(jsonPath("$[0].value").value(45.5));

        // A bin out of service no longer counts
        send(patch("/api/v1/bins/{id}/telemetry", second), ADMIN, "{\"fillLevel\":91,\"condition\":\"OUT_OF_SERVICE\"}")
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/indicators").with(ADMIN)).andExpect(jsonPath("$[0].value").value(0.0));
    }

    @Test
    void finishedTasksFeedTheIndicatorsOnce() throws Exception {
        Map<String, Object> done = Map.of("taskId", 7, "cityId", 1, "onTime", false, "operations", List.of(
                Map.of("operationType", "WASTE_COLLECTION", "quantity", 120.5, "unit", "Kg"),
                Map.of("operationType", "WASTE_COLLECTION", "quantity", 3, "unit", "bags"),
                Map.of("operationType", "TREE_CARE", "quantity", 40, "unit", "kg")));
        receive("done-1", "TaskCompleted", done);
        receive("done-1", "TaskCompleted", done);
        String period = YearMonth.now().toString();
        mockMvc.perform(get("/api/v1/indicators").param("period", period).with(ADMIN)).andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath("$[?(@.indicatorType == 'TASKS_COMPLETED')].value", contains(1.0)))
                .andExpect(jsonPath("$[?(@.indicatorType == 'TASKS_ON_TIME')].value", contains(0.0)))
                .andExpect(jsonPath("$[?(@.indicatorType == 'WASTE_COLLECTED')].value", contains(120.5)));
        mockMvc.perform(get("/api/v1/indicators").param("period", "2020-01").with(ADMIN)).andExpect(jsonPath("$", hasSize(0)));
        mockMvc.perform(get("/api/v1/indicators").with(OTHER_ADMIN)).andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void cancelledTaskGivesItsResourcesBackWithoutCounting() throws Exception {
        reserveTruck(7, "2027-01-04");
        receive("cancel-1", "TaskCancelled", Map.of("taskId", 7, "cityId", 1, "reason", "x"));
        assertThat(reservations.findByTaskIdAndStatus(7L, ReservationStatus.CONFIRMED)).isEmpty();
        assertThat(indicators.count()).isZero();
    }
}
