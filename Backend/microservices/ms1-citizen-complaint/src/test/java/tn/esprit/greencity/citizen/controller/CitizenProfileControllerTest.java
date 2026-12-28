package tn.esprit.greencity.citizen.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import tn.esprit.greencity.citizen.dto.CitizenProfileRequest;
import tn.esprit.greencity.citizen.entity.City;
import tn.esprit.greencity.citizen.repository.CitizenProfileRepository;
import tn.esprit.greencity.citizen.repository.CityRepository;
import tn.esprit.greencity.citizen.repository.ComplaintRepository;
import tn.esprit.greencity.citizen.security.CurrentUser;

@SpringBootTest(properties = "eureka.client.enabled=false")
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CitizenProfileControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ComplaintRepository complaintRepository;

    @Autowired
    private CitizenProfileRepository citizenProfileRepository;

    @Autowired
    private CityRepository cityRepository;

    private City tunis;
    private City ariana;
    private City inactiveCity;

    @BeforeEach
    void setUp() {
        complaintRepository.deleteAll();
        citizenProfileRepository.deleteAll();
        cityRepository.deleteAll();

        tunis = cityRepository.save(new City("Tunis", "Tunis", "Addr 1", "1000", true));
        ariana = cityRepository.save(new City("Ariana", "Ariana", "Addr 2", "2080", true));
        inactiveCity = cityRepository.save(new City("Bizerte", "Bizerte", "Addr 3", "7000", false));
    }

    @Test
    void missingHeadersReturn401() throws Exception {
        mockMvc.perform(get("/api/v1/citizens/me"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(put("/api/v1/citizens/me")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CitizenProfileRequest(tunis.getId()))))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void adminCannotAccessCitizenProfileEndpoints() throws Exception {
        mockMvc.perform(get("/api/v1/citizens/me")
                        .header(CurrentUser.HEADER_USER_ID, "admin-1")
                        .header(CurrentUser.HEADER_USER_ROLE, "ADMIN"))
                .andExpect(status().isForbidden());

        mockMvc.perform(put("/api/v1/citizens/me")
                        .header(CurrentUser.HEADER_USER_ID, "admin-1")
                        .header(CurrentUser.HEADER_USER_ROLE, "ADMIN")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CitizenProfileRequest(tunis.getId()))))
                .andExpect(status().isForbidden());
    }

    @Test
    void getProfileReturns404WhenNotCreatedYet() throws Exception {
        mockMvc.perform(get("/api/v1/citizens/me")
                        .header(CurrentUser.HEADER_USER_ID, "citizen-new")
                        .header(CurrentUser.HEADER_USER_ROLE, "CITIZEN"))
                .andExpect(status().isNotFound());
    }

    @Test
    void citizenCanCreateAndUpdateOwnProfile() throws Exception {
        mockMvc.perform(put("/api/v1/citizens/me")
                        .header(CurrentUser.HEADER_USER_ID, "citizen-1")
                        .header(CurrentUser.HEADER_USER_ROLE, "CITIZEN")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CitizenProfileRequest(tunis.getId()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.keycloakUserId").value("citizen-1"))
                .andExpect(jsonPath("$.city.id").value(tunis.getId()))
                .andExpect(jsonPath("$.city.name").value("Tunis"));

        mockMvc.perform(put("/api/v1/citizens/me")
                        .header(CurrentUser.HEADER_USER_ID, "citizen-1")
                        .header(CurrentUser.HEADER_USER_ROLE, "CITIZEN")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CitizenProfileRequest(ariana.getId()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.city.id").value(ariana.getId()))
                .andExpect(jsonPath("$.city.name").value("Ariana"));

        mockMvc.perform(get("/api/v1/citizens/me")
                        .header(CurrentUser.HEADER_USER_ID, "citizen-1")
                        .header(CurrentUser.HEADER_USER_ROLE, "CITIZEN"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.city.id").value(ariana.getId()));
    }

    @Test
    void putProfileRejectsInactiveCityWith409AndMissingCityWith404() throws Exception {
        mockMvc.perform(put("/api/v1/citizens/me")
                        .header(CurrentUser.HEADER_USER_ID, "citizen-1")
                        .header(CurrentUser.HEADER_USER_ROLE, "CITIZEN")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CitizenProfileRequest(inactiveCity.getId()))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));

        mockMvc.perform(put("/api/v1/citizens/me")
                        .header(CurrentUser.HEADER_USER_ID, "citizen-1")
                        .header(CurrentUser.HEADER_USER_ROLE, "CITIZEN")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CitizenProfileRequest(99999L))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void putProfileRejectsNullCityIdWith400() throws Exception {
        mockMvc.perform(put("/api/v1/citizens/me")
                        .header(CurrentUser.HEADER_USER_ID, "citizen-1")
                        .header(CurrentUser.HEADER_USER_ROLE, "CITIZEN")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.cityId").exists());
    }
}
