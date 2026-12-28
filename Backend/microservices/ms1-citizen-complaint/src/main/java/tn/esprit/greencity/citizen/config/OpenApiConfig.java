package tn.esprit.greencity.citizen.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tn.esprit.greencity.citizen.security.CurrentUser;

@Configuration
public class OpenApiConfig {

    private static final String USER_ID_SCHEME = "X-User-Id";
    private static final String USER_ROLE_SCHEME = "X-User-Role";

    @Bean
    public OpenAPI serviceOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("MS1 — Citizen & Complaint Management")
                        .description("GreenCity Platform — Citizen profiles, municipalities, environmental complaints, attachments, and validation.")
                        .version("1.0.0"))
                .components(new Components()
                        .addSecuritySchemes(USER_ID_SCHEME, new SecurityScheme()
                                .type(SecurityScheme.Type.APIKEY)
                                .in(SecurityScheme.In.HEADER)
                                .name(CurrentUser.HEADER_USER_ID)
                                .description("Temporary local user identifier (replaced by Keycloak JWT sub claim in Phase 2)"))
                        .addSecuritySchemes(USER_ROLE_SCHEME, new SecurityScheme()
                                .type(SecurityScheme.Type.APIKEY)
                                .in(SecurityScheme.In.HEADER)
                                .name(CurrentUser.HEADER_USER_ROLE)
                                .description("Temporary local user role: CITIZEN or ADMIN (replaced by Keycloak JWT role in Phase 2)")))
                .addSecurityItem(new SecurityRequirement()
                        .addList(USER_ID_SCHEME)
                        .addList(USER_ROLE_SCHEME));
    }
}
