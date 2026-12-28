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

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import tn.esprit.greencity.citizen.dto.CityRequest;
import tn.esprit.greencity.citizen.entity.City;
import tn.esprit.greencity.citizen.repository.CitizenProfileRepository;
import tn.esprit.greencity.citizen.repository.CityRepository;
import tn.esprit.greencity.citizen.repository.ComplaintRepository;
import tn.esprit.greencity.citizen.security.CurrentUser;

@SpringBootTest(properties = "eureka.client.enabled=false")
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CityControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private CityRepository cityRepository;

    @Autowired
    private CitizenProfileRepository citizenProfileRepository;

    @Autowired
    private ComplaintRepository complaintRepository;

    @BeforeEach
    void setUp() {
        complaintRepository.deleteAll();
        citizenProfileRepository.deleteAll();
        cityRepository.deleteAll();
    }

    @Test
    void testProfileDoesNotSeedCities() {
        assertThat(cityRepository.count()).isZero();
    }

    @Test
    void missingHeadersReturn401() throws Exception {
        mockMvc.perform(get("/api/v1/cities"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));

        mockMvc.perform(post("/api/v1/cities")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new CityRequest("Tunis", "Tunis", "Main St", "1000"))))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void invalidRoleReturns403() throws Exception {
        mockMvc.perform(get("/api/v1/cities")
                        .header(CurrentUser.HEADER_USER_ID, "user-1")
                        .header(CurrentUser.HEADER_USER_ROLE, "EMPLOYEE"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    void adminCanCreateCityAndDuplicateCheckIsCaseInsensitive() throws Exception {
        CityRequest request = new CityRequest("Tunis", "Tunis", "Avenue Bourguiba", "1000");

        mockMvc.perform(post("/api/v1/cities")
                        .header(CurrentUser.HEADER_USER_ID, "admin-1")
                        .header(CurrentUser.HEADER_USER_ROLE, "ADMIN")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.name").value("Tunis"))
                .andExpect(jsonPath("$.region").value("Tunis"))
                .andExpect(jsonPath("$.address").value("Avenue Bourguiba"))
                .andExpect(jsonPath("$.postalCode").value("1000"))
                .andExpect(jsonPath("$.isActive").value(true));

        CityRequest duplicate = new CityRequest("  tunis ", "Grand Tunis", "Other St", "1000");

        mockMvc.perform(post("/api/v1/cities")
                        .header(CurrentUser.HEADER_USER_ID, "admin-1")
                        .header(CurrentUser.HEADER_USER_ROLE, "ADMIN")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(duplicate)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));
    }

    @Test
    void createCityValidationErrorsReturn400() throws Exception {
        CityRequest invalid = new CityRequest("", " ", null, "");

        mockMvc.perform(post("/api/v1/cities")
                        .header(CurrentUser.HEADER_USER_ID, "admin-1")
                        .header(CurrentUser.HEADER_USER_ROLE, "ADMIN")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalid)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.fieldErrors.name").exists())
                .andExpect(jsonPath("$.fieldErrors.region").exists())
                .andExpect(jsonPath("$.fieldErrors.address").exists())
                .andExpect(jsonPath("$.fieldErrors.postalCode").exists());
    }

    @Test
    void citizenCannotCreateUpdateDeleteOrListInactiveCities() throws Exception {
        City city = cityRepository.save(new City("Ariana", "Ariana", "Rue 1", "2080", true));
        CityRequest payload = new CityRequest("Ariana", "Ariana", "Rue 2", "2080");

        mockMvc.perform(post("/api/v1/cities")
                        .header(CurrentUser.HEADER_USER_ID, "citizen-1")
                        .header(CurrentUser.HEADER_USER_ROLE, "CITIZEN")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isForbidden());

        mockMvc.perform(put("/api/v1/cities/{id}", city.getId())
                        .header(CurrentUser.HEADER_USER_ID, "citizen-1")
                        .header(CurrentUser.HEADER_USER_ROLE, "CITIZEN")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/v1/cities/{id}", city.getId())
                        .header(CurrentUser.HEADER_USER_ID, "citizen-1")
                        .header(CurrentUser.HEADER_USER_ROLE, "CITIZEN"))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/cities")
                        .param("includeInactive", "true")
                        .header(CurrentUser.HEADER_USER_ID, "citizen-1")
                        .header(CurrentUser.HEADER_USER_ROLE, "CITIZEN"))
                .andExpect(status().isForbidden());
    }

    @Test
    void listFiltersInactiveCitiesAndAdminCanIncludeInactive() throws Exception {
        cityRepository.save(new City("Tunis", "Tunis", "Addr 1", "1000", true));
        cityRepository.save(new City("Sfax", "Sfax", "Addr 2", "3000", false));

        mockMvc.perform(get("/api/v1/cities")
                        .header(CurrentUser.HEADER_USER_ID, "citizen-1")
                        .header(CurrentUser.HEADER_USER_ROLE, "CITIZEN"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].name").value("Tunis"));

        mockMvc.perform(get("/api/v1/cities")
                        .header(CurrentUser.HEADER_USER_ID, "admin-1")
                        .header(CurrentUser.HEADER_USER_ROLE, "ADMIN"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));

        mockMvc.perform(get("/api/v1/cities")
                        .param("includeInactive", "true")
                        .header(CurrentUser.HEADER_USER_ID, "admin-1")
                        .header(CurrentUser.HEADER_USER_ROLE, "ADMIN"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));
    }

    @Test
    void getByIdWorksForAnyRoleAndReturns404WhenMissing() throws Exception {
        City city = cityRepository.save(new City("Sousse", "Sousse", "Corniche", "4000", true));

        mockMvc.perform(get("/api/v1/cities/{id}", city.getId())
                        .header(CurrentUser.HEADER_USER_ID, "citizen-1")
                        .header(CurrentUser.HEADER_USER_ROLE, "CITIZEN"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Sousse"));

        mockMvc.perform(get("/api/v1/cities/{id}", 99999L)
                        .header(CurrentUser.HEADER_USER_ID, "admin-1")
                        .header(CurrentUser.HEADER_USER_ROLE, "ADMIN"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void updateAllowsSameIdentityButRejectsDuplicateWithAnotherCity() throws Exception {
        City tunis = cityRepository.save(new City("Tunis", "Tunis", "Old Addr", "1000", true));
        City sfax = cityRepository.save(new City("Sfax", "Sfax", "Addr Sfax", "3000", true));

        CityRequest selfUpdate = new CityRequest("tunis", "Grand Tunis", "New Addr", "1000");

        mockMvc.perform(put("/api/v1/cities/{id}", tunis.getId())
                        .header(CurrentUser.HEADER_USER_ID, "admin-1")
                        .header(CurrentUser.HEADER_USER_ROLE, "ADMIN")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(selfUpdate)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.region").value("Grand Tunis"))
                .andExpect(jsonPath("$.address").value("New Addr"));

        CityRequest collision = new CityRequest("TUNIS", "Sfax", "Addr", "1000");

        mockMvc.perform(put("/api/v1/cities/{id}", sfax.getId())
                        .header(CurrentUser.HEADER_USER_ID, "admin-1")
                        .header(CurrentUser.HEADER_USER_ROLE, "ADMIN")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(collision)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));

        mockMvc.perform(put("/api/v1/cities/{id}", 99999L)
                        .header(CurrentUser.HEADER_USER_ID, "admin-1")
                        .header(CurrentUser.HEADER_USER_ROLE, "ADMIN")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(selfUpdate)))
                .andExpect(status().isNotFound());
    }

    @Test
    void deleteSoftDeactivatesCity() throws Exception {
        City city = cityRepository.save(new City("Bizerte", "Bizerte", "Port", "7000", true));

        mockMvc.perform(delete("/api/v1/cities/{id}", city.getId())
                        .header(CurrentUser.HEADER_USER_ID, "admin-1")
                        .header(CurrentUser.HEADER_USER_ROLE, "ADMIN"))
                .andExpect(status().isNoContent());

        assertThat(cityRepository.findById(city.getId()))
                .isPresent()
                .get()
                .extracting(City::isActive)
                .isEqualTo(false);

        mockMvc.perform(get("/api/v1/cities")
                        .header(CurrentUser.HEADER_USER_ID, "admin-1")
                        .header(CurrentUser.HEADER_USER_ROLE, "ADMIN"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        mockMvc.perform(delete("/api/v1/cities/{id}", 99999L)
                        .header(CurrentUser.HEADER_USER_ID, "admin-1")
                        .header(CurrentUser.HEADER_USER_ROLE, "ADMIN"))
                .andExpect(status().isNotFound());
    }
}
