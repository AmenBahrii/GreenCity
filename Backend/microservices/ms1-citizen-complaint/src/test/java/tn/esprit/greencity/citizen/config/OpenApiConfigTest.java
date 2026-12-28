package tn.esprit.greencity.citizen.config;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(properties = "eureka.client.enabled=false")
@AutoConfigureMockMvc
class OpenApiConfigTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void openApiExposesTemporaryAuthHeadersAndRealComplaintsEndpoint() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.components.securitySchemes['X-User-Id'].in").value("header"))
                .andExpect(jsonPath("$.components.securitySchemes['X-User-Id'].name").value("X-User-Id"))
                .andExpect(jsonPath("$.components.securitySchemes['X-User-Role'].in").value("header"))
                .andExpect(jsonPath("$.components.securitySchemes['X-User-Role'].name").value("X-User-Role"))
                .andExpect(jsonPath("$.paths['/hello']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/complaints'].get").exists())
                .andExpect(jsonPath("$.paths['/api/v1/complaints'].post").exists())
                .andExpect(jsonPath("$.paths['/api/v1/citizens/me'].get").exists())
                .andExpect(jsonPath("$.paths['/api/v1/cities'].get").exists());
    }

    @Test
    void complaintsEndpointRequiresAuthHeaders() throws Exception {
        mockMvc.perform(get("/api/v1/complaints"))
                .andExpect(status().isUnauthorized());
    }
}
