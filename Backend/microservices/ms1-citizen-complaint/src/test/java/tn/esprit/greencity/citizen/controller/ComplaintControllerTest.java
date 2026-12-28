package tn.esprit.greencity.citizen.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tn.esprit.greencity.citizen.dto.CreateComplaintRequest;
import tn.esprit.greencity.citizen.dto.UpdateComplaintRequest;
import tn.esprit.greencity.citizen.entity.CitizenProfile;
import tn.esprit.greencity.citizen.entity.City;
import tn.esprit.greencity.citizen.entity.Complaint;
import tn.esprit.greencity.citizen.entity.ComplaintStatus;
import tn.esprit.greencity.citizen.entity.Priority;
import tn.esprit.greencity.citizen.entity.ProblemCategory;
import tn.esprit.greencity.citizen.repository.CitizenProfileRepository;
import tn.esprit.greencity.citizen.repository.CityRepository;
import tn.esprit.greencity.citizen.repository.ComplaintRepository;
import tn.esprit.greencity.citizen.repository.ComplaintStatusHistoryRepository;
import tn.esprit.greencity.citizen.security.CurrentUser;

@SpringBootTest(properties = "eureka.client.enabled=false")
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ComplaintControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ComplaintStatusHistoryRepository historyRepository;

    @Autowired
    private ComplaintRepository complaintRepository;

    @Autowired
    private CitizenProfileRepository citizenProfileRepository;

    @Autowired
    private CityRepository cityRepository;

    private City tunis;
    private City sfax;

    @BeforeEach
    void setUp() {
        historyRepository.deleteAll();
        complaintRepository.deleteAll();
        citizenProfileRepository.deleteAll();
        cityRepository.deleteAll();

        tunis = cityRepository.save(new City("Tunis", "Tunis", "Addr 1", "1000", true));
        sfax = cityRepository.save(new City("Sfax", "Sfax", "Addr 2", "3000", true));

        citizenProfileRepository.save(new CitizenProfile("citizen-a", tunis));
        citizenProfileRepository.save(new CitizenProfile("citizen-b", sfax));
    }

    private Long createComplaintFor(String userId, CreateComplaintRequest request) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/complaints")
                        .header(CurrentUser.HEADER_USER_ID, userId)
                        .header(CurrentUser.HEADER_USER_ROLE, "CITIZEN")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        return json.get("id").asLong();
    }

    @Test
    void createComplaintCopiesHomeCityDefaultsPriorityAndWritesHistoryRow() throws Exception {
        CreateComplaintRequest request = new CreateComplaintRequest(
                ProblemCategory.OVERFLOWING_BIN,
                "Bin overflowing near park",
                "The bin at the entrance has not been emptied for 3 days.",
                36.8065,
                10.1815,
                null
        );

        MvcResult result = mockMvc.perform(post("/api/v1/complaints")
                        .header(CurrentUser.HEADER_USER_ID, "citizen-a")
                        .header(CurrentUser.HEADER_USER_ROLE, "CITIZEN")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.citizenKeycloakId").value("citizen-a"))
                .andExpect(jsonPath("$.cityId").value(tunis.getId()))
                .andExpect(jsonPath("$.cityName").value("Tunis"))
                .andExpect(jsonPath("$.priority").value("MEDIUM"))
                .andExpect(jsonPath("$.status").value("SUBMITTED"))
                .andExpect(jsonPath("$.createdAt").exists())
                .andReturn();

        Long id = objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(get("/api/v1/complaints/{id}", id)
                        .header(CurrentUser.HEADER_USER_ID, "citizen-a")
                        .header(CurrentUser.HEADER_USER_ROLE, "CITIZEN"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.city.id").value(tunis.getId()))
                .andExpect(jsonPath("$.history", hasSize(1)))
                .andExpect(jsonPath("$.history[0].oldStatus").doesNotExist())
                .andExpect(jsonPath("$.history[0].newStatus").value("SUBMITTED"))
                .andExpect(jsonPath("$.history[0].changedBy").value("citizen-a"))
                .andExpect(jsonPath("$.history[0].changedAt").exists());
    }

    @Test
    void complaintKeepsOriginalCityAfterCitizenMoves() throws Exception {
        Long id = createComplaintFor("citizen-a", new CreateComplaintRequest(
                ProblemCategory.ROAD_DAMAGE, "Pothole", "Large pothole on main avenue", 36.8, 10.1, Priority.HIGH));

        CitizenProfile profile = citizenProfileRepository.findByKeycloakUserId("citizen-a").orElseThrow();
        profile.setCity(sfax);
        citizenProfileRepository.save(profile);

        mockMvc.perform(get("/api/v1/complaints/{id}", id)
                        .header(CurrentUser.HEADER_USER_ID, "citizen-a")
                        .header(CurrentUser.HEADER_USER_ROLE, "CITIZEN"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.city.id").value(tunis.getId()))
                .andExpect(jsonPath("$.priority").value("HIGH"));
    }

    @Test
    void createComplaintFailsWith409WhenNoProfileOrInactiveCity() throws Exception {
        CreateComplaintRequest request = new CreateComplaintRequest(
                ProblemCategory.OTHER, "Title", "Desc", 36.8, 10.1, null);

        mockMvc.perform(post("/api/v1/complaints")
                        .header(CurrentUser.HEADER_USER_ID, "citizen-no-profile")
                        .header(CurrentUser.HEADER_USER_ROLE, "CITIZEN")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isConflict());

        tunis.setActive(false);
        cityRepository.save(tunis);

        mockMvc.perform(post("/api/v1/complaints")
                        .header(CurrentUser.HEADER_USER_ID, "citizen-a")
                        .header(CurrentUser.HEADER_USER_ROLE, "CITIZEN")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isConflict());
    }

    @Test
    void createComplaintRejectsAdminWith403AndInvalidCoordinatesWith400() throws Exception {
        CreateComplaintRequest valid = new CreateComplaintRequest(
                ProblemCategory.WATER_LEAK, "Leak", "Pipe burst", 36.8, 10.1, Priority.CRITICAL);

        mockMvc.perform(post("/api/v1/complaints")
                        .header(CurrentUser.HEADER_USER_ID, "admin-1")
                        .header(CurrentUser.HEADER_USER_ROLE, "ADMIN")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(valid)))
                .andExpect(status().isForbidden());

        CreateComplaintRequest badCoords = new CreateComplaintRequest(
                ProblemCategory.WATER_LEAK, "", " ", 95.0, -190.0, null);

        mockMvc.perform(post("/api/v1/complaints")
                        .header(CurrentUser.HEADER_USER_ID, "citizen-a")
                        .header(CurrentUser.HEADER_USER_ROLE, "CITIZEN")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(badCoords)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.title").exists())
                .andExpect(jsonPath("$.fieldErrors.description").exists())
                .andExpect(jsonPath("$.fieldErrors.latitude").exists())
                .andExpect(jsonPath("$.fieldErrors.longitude").exists());
    }

    @Test
    void citizenNeverSeesAnotherCitizensComplaintEvenWithCityFilterAndAdminCanFilterByCity() throws Exception {
        Long idA = createComplaintFor("citizen-a", new CreateComplaintRequest(
                ProblemCategory.ILLEGAL_DUMPING, "Dump A", "Desc A", 36.8, 10.1, Priority.LOW));
        Long idB = createComplaintFor("citizen-b", new CreateComplaintRequest(
                ProblemCategory.DAMAGED_TREE, "Tree B", "Desc B", 34.7, 10.7, Priority.HIGH));

        // Citizen A without filter sees only A
        mockMvc.perform(get("/api/v1/complaints")
                        .header(CurrentUser.HEADER_USER_ID, "citizen-a")
                        .header(CurrentUser.HEADER_USER_ROLE, "CITIZEN"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].id").value(idA));

        // Citizen A filtering by Citizen B's city sees nothing (never sees B)
        mockMvc.perform(get("/api/v1/complaints")
                        .param("cityId", sfax.getId().toString())
                        .header(CurrentUser.HEADER_USER_ID, "citizen-a")
                        .header(CurrentUser.HEADER_USER_ROLE, "CITIZEN"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(0)));

        // Citizen A trying to read Citizen B's complaint directly gets 403
        mockMvc.perform(get("/api/v1/complaints/{id}", idB)
                        .header(CurrentUser.HEADER_USER_ID, "citizen-a")
                        .header(CurrentUser.HEADER_USER_ROLE, "CITIZEN"))
                .andExpect(status().isForbidden());

        // Admin sees all complaints across cities and can filter by cityId and status
        mockMvc.perform(get("/api/v1/complaints")
                        .param("page", "0")
                        .param("size", "1")
                        .header(CurrentUser.HEADER_USER_ID, "admin-1")
                        .header(CurrentUser.HEADER_USER_ROLE, "ADMIN"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content", hasSize(1)));

        mockMvc.perform(get("/api/v1/complaints")
                        .param("cityId", sfax.getId().toString())
                        .param("status", "SUBMITTED")
                        .header(CurrentUser.HEADER_USER_ID, "admin-1")
                        .header(CurrentUser.HEADER_USER_ROLE, "ADMIN"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].id").value(idB));

        // Admin can read any complaint detail
        mockMvc.perform(get("/api/v1/complaints/{id}", idB)
                        .header(CurrentUser.HEADER_USER_ID, "admin-1")
                        .header(CurrentUser.HEADER_USER_ROLE, "ADMIN"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(idB));
    }

    @Test
    void onlyOwnerCanUpdateWhileSubmitted() throws Exception {
        Long id = createComplaintFor("citizen-a", new CreateComplaintRequest(
                ProblemCategory.STREET_CLEANING, "Dirty street", "Needs sweeping", 36.8, 10.1, Priority.LOW));

        UpdateComplaintRequest update = new UpdateComplaintRequest(
                ProblemCategory.ILLEGAL_DUMPING,
                "Updated title",
                "Updated description",
                36.85,
                10.2,
                Priority.CRITICAL
        );

        // Other citizen forbidden
        mockMvc.perform(put("/api/v1/complaints/{id}", id)
                        .header(CurrentUser.HEADER_USER_ID, "citizen-b")
                        .header(CurrentUser.HEADER_USER_ROLE, "CITIZEN")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(update)))
                .andExpect(status().isForbidden());

        // Admin forbidden (owner only)
        mockMvc.perform(put("/api/v1/complaints/{id}", id)
                        .header(CurrentUser.HEADER_USER_ID, "admin-1")
                        .header(CurrentUser.HEADER_USER_ROLE, "ADMIN")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(update)))
                .andExpect(status().isForbidden());

        // Owner succeeds
        mockMvc.perform(put("/api/v1/complaints/{id}", id)
                        .header(CurrentUser.HEADER_USER_ID, "citizen-a")
                        .header(CurrentUser.HEADER_USER_ROLE, "CITIZEN")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(update)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.category").value("ILLEGAL_DUMPING"))
                .andExpect(jsonPath("$.title").value("Updated title"))
                .andExpect(jsonPath("$.description").value("Updated description"))
                .andExpect(jsonPath("$.latitude").value(36.85))
                .andExpect(jsonPath("$.longitude").value(10.2))
                .andExpect(jsonPath("$.priority").value("CRITICAL"))
                .andExpect(jsonPath("$.cityId").value(tunis.getId()))
                .andExpect(jsonPath("$.status").value("SUBMITTED"));

        // Non-SUBMITTED complaint returns 409
        Complaint saved = complaintRepository.findById(id).orElseThrow();
        saved.setStatus(ComplaintStatus.UNDER_REVIEW);
        complaintRepository.save(saved);

        mockMvc.perform(put("/api/v1/complaints/{id}", id)
                        .header(CurrentUser.HEADER_USER_ID, "citizen-a")
                        .header(CurrentUser.HEADER_USER_ROLE, "CITIZEN")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(update)))
                .andExpect(status().isConflict());
    }

    @Test
    void onlyOwnerCanHardDeleteWhileSubmittedAndHistoryIsRemoved() throws Exception {
        Long id = createComplaintFor("citizen-a", new CreateComplaintRequest(
                ProblemCategory.OTHER, "Issue", "Details", 36.8, 10.1, Priority.MEDIUM));

        // Other citizen forbidden
        mockMvc.perform(delete("/api/v1/complaints/{id}", id)
                        .header(CurrentUser.HEADER_USER_ID, "citizen-b")
                        .header(CurrentUser.HEADER_USER_ROLE, "CITIZEN"))
                .andExpect(status().isForbidden());

        // Admin forbidden (owner only)
        mockMvc.perform(delete("/api/v1/complaints/{id}", id)
                        .header(CurrentUser.HEADER_USER_ID, "admin-1")
                        .header(CurrentUser.HEADER_USER_ROLE, "ADMIN"))
                .andExpect(status().isForbidden());

        // Non-SUBMITTED returns 409
        Complaint saved = complaintRepository.findById(id).orElseThrow();
        saved.setStatus(ComplaintStatus.VALIDATED);
        complaintRepository.save(saved);

        mockMvc.perform(delete("/api/v1/complaints/{id}", id)
                        .header(CurrentUser.HEADER_USER_ID, "citizen-a")
                        .header(CurrentUser.HEADER_USER_ROLE, "CITIZEN"))
                .andExpect(status().isConflict());

        // Restore SUBMITTED -> hard delete succeeds and cascades history
        saved.setStatus(ComplaintStatus.SUBMITTED);
        complaintRepository.save(saved);

        mockMvc.perform(delete("/api/v1/complaints/{id}", id)
                        .header(CurrentUser.HEADER_USER_ID, "citizen-a")
                        .header(CurrentUser.HEADER_USER_ROLE, "CITIZEN"))
                .andExpect(status().isNoContent());

        assertThat(complaintRepository.findById(id)).isEmpty();
        assertThat(historyRepository.findByComplaintIdOrderByChangedAtAscIdAsc(id)).isEmpty();
    }
}
