package tn.esprit.greencity.citizen.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static tn.esprit.greencity.citizen.security.TestTokens.admin;
import static tn.esprit.greencity.citizen.security.TestTokens.adminWithoutCity;
import static tn.esprit.greencity.citizen.security.TestTokens.citizen;
import static tn.esprit.greencity.citizen.security.TestTokens.employee;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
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
    void missingTokenReturns401() throws Exception {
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
    void accountWithoutGreenCityRoleReturns403AndEmployeeCanReadCities() throws Exception {
        mockMvc.perform(get("/api/v1/cities").with(employee("user-1")))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/cities").with(jwt()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    void adminCanCreateCityAndDuplicateCheckIsCaseInsensitive() throws Exception {
        CityRequest request = new CityRequest("Tunis", "Tunis", "Avenue Bourguiba", "1000");

        mockMvc.perform(post("/api/v1/cities")
                        .with(adminWithoutCity("admin-1"))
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
                        .with(adminWithoutCity("admin-1"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(duplicate)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));
    }

    @Test
    void createCityValidationErrorsReturn400() throws Exception {
        CityRequest invalid = new CityRequest("", " ", null, "");

        mockMvc.perform(post("/api/v1/cities")
                        .with(adminWithoutCity("admin-1"))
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
                        .with(citizen("citizen-1"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isForbidden());

        mockMvc.perform(put("/api/v1/cities/{id}", city.getId())
                        .with(citizen("citizen-1"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/v1/cities/{id}", city.getId())
                        .with(citizen("citizen-1")))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/cities")
                        .param("includeInactive", "true")
                        .with(citizen("citizen-1")))
                .andExpect(status().isForbidden());
    }

    @Test
    void listFiltersInactiveCitiesAndAdminCanIncludeInactive() throws Exception {
        cityRepository.save(new City("Tunis", "Tunis", "Addr 1", "1000", true));
        cityRepository.save(new City("Sfax", "Sfax", "Addr 2", "3000", false));

        mockMvc.perform(get("/api/v1/cities")
                        .with(citizen("citizen-1")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].name").value("Tunis"));

        mockMvc.perform(get("/api/v1/cities")
                        .with(adminWithoutCity("admin-1")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));

        mockMvc.perform(get("/api/v1/cities")
                        .param("includeInactive", "true")
                        .with(adminWithoutCity("admin-1")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));
    }

    @Test
    void getByIdWorksForAnyRoleAndReturns404WhenMissing() throws Exception {
        City city = cityRepository.save(new City("Sousse", "Sousse", "Corniche", "4000", true));

        mockMvc.perform(get("/api/v1/cities/{id}", city.getId())
                        .with(citizen("citizen-1")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Sousse"));

        mockMvc.perform(get("/api/v1/cities/{id}", 99999L)
                        .with(adminWithoutCity("admin-1")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void updateAllowsSameIdentityButRejectsDuplicateWithAnotherCity() throws Exception {
        City tunis = cityRepository.save(new City("Tunis", "Tunis", "Old Addr", "1000", true));
        City sfax = cityRepository.save(new City("Sfax", "Sfax", "Addr Sfax", "3000", true));

        CityRequest selfUpdate = new CityRequest("tunis", "Grand Tunis", "New Addr", "1000");

        mockMvc.perform(put("/api/v1/cities/{id}", tunis.getId())
                        .with(admin("admin-1", tunis.getId()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(selfUpdate)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.region").value("Grand Tunis"))
                .andExpect(jsonPath("$.address").value("New Addr"));

        CityRequest collision = new CityRequest("TUNIS", "Sfax", "Addr", "1000");

        mockMvc.perform(put("/api/v1/cities/{id}", sfax.getId())
                        .with(admin("admin-1", sfax.getId()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(collision)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));

        mockMvc.perform(put("/api/v1/cities/{id}", 99999L)
                        .with(adminWithoutCity("admin-1"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(selfUpdate)))
                .andExpect(status().isNotFound());
    }

    @Test
    void deleteSoftDeactivatesCity() throws Exception {
        City city = cityRepository.save(new City("Bizerte", "Bizerte", "Port", "7000", true));

        mockMvc.perform(delete("/api/v1/cities/{id}", city.getId())
                        .with(admin("admin-1", city.getId())))
                .andExpect(status().isNoContent());

        assertThat(cityRepository.findById(city.getId()))
                .isPresent()
                .get()
                .extracting(City::isActive)
                .isEqualTo(false);

        mockMvc.perform(get("/api/v1/cities")
                        .with(adminWithoutCity("admin-1")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        mockMvc.perform(delete("/api/v1/cities/{id}", 99999L)
                        .with(adminWithoutCity("admin-1")))
                .andExpect(status().isNotFound());
    }

    @Test
    void adminCannotChangeAnotherCity() throws Exception {
        City tunis = cityRepository.save(new City("Tunis", "Tunis", "Addr", "1000", true));
        City sfax = cityRepository.save(new City("Sfax", "Sfax", "Addr", "3000", true));
        String body = objectMapper.writeValueAsString(new CityRequest("Renamed", "Sfax", "Addr", "3000"));

        for (var caller : List.of(admin("admin-1", tunis.getId()), adminWithoutCity("admin-2"))) {
            mockMvc.perform(put("/api/v1/cities/{id}", sfax.getId()).with(caller)
                            .contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isForbidden());
            mockMvc.perform(delete("/api/v1/cities/{id}", sfax.getId()).with(caller))
                    .andExpect(status().isForbidden());
        }

        City unchanged = cityRepository.findById(sfax.getId()).orElseThrow();
        assertThat(unchanged.getName()).isEqualTo("Sfax");
        assertThat(unchanged.isActive()).isTrue();
    }
}
