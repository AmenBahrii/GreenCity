package tn.esprit.greencity.resources.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static tn.esprit.greencity.resources.security.TestTokens.admin;
import static tn.esprit.greencity.resources.security.TestTokens.employee;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import tn.esprit.greencity.resources.entity.Equipment;
import tn.esprit.greencity.resources.entity.ReservationStatus;
import tn.esprit.greencity.resources.entity.Vehicle;
import tn.esprit.greencity.resources.entity.VehicleType;
import tn.esprit.greencity.resources.messaging.DomainEvent;
import tn.esprit.greencity.resources.messaging.OutboxEventRepository;
import tn.esprit.greencity.resources.messaging.TaskEventListener;
import tn.esprit.greencity.resources.repository.EquipmentRepository;
import tn.esprit.greencity.resources.repository.ReservationRepository;
import tn.esprit.greencity.resources.repository.VehicleRepository;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ReservationControllerTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private VehicleRepository vehicles;
    @Autowired
    private EquipmentRepository equipment;
    @Autowired
    private ReservationRepository reservations;
    @Autowired
    private OutboxEventRepository outbox;
    @Autowired
    private TaskEventListener listener;

    private Long truck;
    private Long cones;

    @BeforeEach
    void setUp() {
        reservations.deleteAll();
        vehicles.deleteAll();
        equipment.deleteAll();
        outbox.deleteAll();
        truck = vehicles.save(new Vehicle("T1", VehicleType.TRUCK, "Iveco", "Daily", 1000, 1L)).getId();
        cones = equipment.save(new Equipment("Cones", "Safety", 10, 1L)).getId();
    }

    private String vehicle() {
        return "{\"resourceType\":\"VEHICLE\",\"resourceId\":%d,\"quantity\":1}".formatted(truck);
    }

    private String cones(int quantity) {
        return "{\"resourceType\":\"EQUIPMENT\",\"resourceId\":%d,\"quantity\":%d}".formatted(cones, quantity);
    }

    private ResultActions reserve(long task, int fromHour, int toHour, String... items) throws Exception {
        String body = "{\"taskId\":%d,\"startDate\":\"2027-01-04T%02d:00\",\"endDate\":\"2027-01-04T%02d:00\",\"resources\":[%s]}"
                .formatted(task, fromHour, toHour, String.join(",", items));
        return mockMvc.perform(post("/api/v1/reservations").with(admin("a", 1L))
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private long confirmed(long task) {
        return reservations.findByTaskIdAndStatus(task, ReservationStatus.CONFIRMED).size();
    }

    @Test
    void sameVehicleCannotServeTwoTasksAtTheSameTime() throws Exception {
        reserve(1, 8, 12, vehicle()).andExpect(status().isCreated()).andExpect(jsonPath("$", hasSize(1)));
        reserve(2, 11, 14, vehicle()).andExpect(status().isConflict());
        reserve(2, 12, 14, vehicle()).andExpect(status().isCreated());
        assertThat(outbox.count()).isEqualTo(2);
    }

    @Test
    void equipmentIsLimitedByItsQuantity() throws Exception {
        reserve(1, 8, 12, cones(6)).andExpect(status().isCreated());
        reserve(2, 8, 12, cones(5)).andExpect(status().isConflict());
        reserve(2, 8, 12, cones(4)).andExpect(status().isCreated());
    }

    @Test
    void reservesEverythingOrNothing() throws Exception {
        reserve(1, 8, 12, cones(8)).andExpect(status().isCreated());
        reserve(2, 8, 12, vehicle(), cones(5)).andExpect(status().isConflict());

        assertThat(confirmed(2)).isZero();
        assertThat(outbox.count()).isEqualTo(1);
    }

    @Test
    void repeatingACallDoesNotConflictWithItself() throws Exception {
        reserve(1, 8, 12, vehicle(), cones(10)).andExpect(status().isCreated());
        reserve(1, 8, 12, vehicle(), cones(10)).andExpect(status().isCreated());
        assertThat(confirmed(1)).isEqualTo(2);

        // A refused change keeps what the task already had
        reserve(2, 13, 14, vehicle()).andExpect(status().isCreated());
        reserve(1, 13, 14, vehicle()).andExpect(status().isConflict());
        assertThat(confirmed(1)).isEqualTo(2);
    }

    @Test
    void vehicleInMaintenanceIsRefusedAndListedAsNotFree() throws Exception {
        mockMvc.perform(patch("/api/v1/vehicles/{id}/status", truck).with(admin("a", 1L))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"MAINTENANCE\"}"))
                .andExpect(status().isOk());

        reserve(1, 8, 12, vehicle()).andExpect(status().isConflict());
        mockMvc.perform(get("/api/v1/vehicles").param("from", "2027-01-04T08:00").param("to", "2027-01-04T12:00")
                        .with(admin("a", 1L)))
                .andExpect(jsonPath("$[*].freeForPeriod", contains(false)));
    }

    @Test
    void listsShowWhatIsLeftForThePeriod() throws Exception {
        reserve(1, 8, 12, cones(6)).andExpect(status().isCreated());

        mockMvc.perform(get("/api/v1/equipment").param("from", "2027-01-04T10:00").param("to", "2027-01-04T13:00")
                        .with(admin("a", 1L)))
                .andExpect(jsonPath("$[0].freeForPeriod").value(4));
        mockMvc.perform(get("/api/v1/equipment").with(admin("a", 1L)))
                .andExpect(jsonPath("$[0].quantity").value(10))
                .andExpect(jsonPath("$[0].freeForPeriod").doesNotExist());
    }

    @Test
    void onlyTheAdminOfTheCity() throws Exception {
        String body = "{\"taskId\":1,\"startDate\":\"2027-01-04T08:00\",\"endDate\":\"2027-01-04T09:00\",\"resources\":[%s]}"
                .formatted(vehicle());
        for (var caller : new Object[] {admin("b", 2L), employee("e")}) {
            mockMvc.perform(post("/api/v1/reservations")
                            .with((org.springframework.test.web.servlet.request.RequestPostProcessor) caller)
                            .contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isForbidden());
        }
        reserve(1, 8, 12, vehicle()).andExpect(status().isCreated());
        Long id = reservations.findByTaskIdAndStatus(1L, ReservationStatus.CONFIRMED).get(0).getId();
        mockMvc.perform(delete("/api/v1/reservations/{id}", id).with(admin("b", 2L))).andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/v1/reservations/{id}", id).with(admin("a", 1L))).andExpect(status().isNoContent());
        mockMvc.perform(get("/api/v1/vehicles").with(admin("b", 2L))).andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void completedTaskGivesItsResourcesBackOnce() throws Exception {
        reserve(1, 8, 12, vehicle()).andExpect(status().isCreated());
        DomainEvent event = new DomainEvent("event-1", "TaskCompleted", Instant.now(),
                objectMapper.valueToTree(Map.of("taskId", 1)));
        Message message = new Message(objectMapper.writeValueAsString(event).getBytes(StandardCharsets.UTF_8));

        listener.receive(message);
        assertThat(confirmed(1)).isZero();

        // The same event again must not touch a newer reservation
        reserve(1, 8, 12, vehicle()).andExpect(status().isCreated());
        listener.receive(message);
        assertThat(confirmed(1)).isEqualTo(1);
    }
}
