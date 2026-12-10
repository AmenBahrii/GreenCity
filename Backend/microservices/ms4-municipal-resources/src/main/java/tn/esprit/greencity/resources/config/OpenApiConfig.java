package tn.esprit.greencity.resources.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {
    @Bean
    public OpenAPI serviceOpenAPI() {
        return new OpenAPI().info(new Info()
                .title("MS4 — Municipal Resources & Environment")
                .description("Validation 1 Microservice Skeleton — GreenCity Platform")
                .version("1.0.0"));
    }
}
