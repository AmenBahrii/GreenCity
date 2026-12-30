package tn.esprit.greencity.gateway;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.reactive.AutoConfigureWebTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.http.HttpMethod;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Mono;

/** No service is running here, so 503 means "the gateway let the request through". */
@SpringBootTest(properties = "eureka.client.enabled=false")
@AutoConfigureWebTestClient
class SecurityConfigTest {

    @TestConfiguration
    static class FakeKeycloak {
        /** The token is simply the list of roles, for example "CITIZEN.ADMIN". */
        @Bean
        ReactiveJwtDecoder jwtDecoder() {
            return token -> token.equals("forged")
                    ? Mono.error(new BadJwtException("bad signature"))
                    : Mono.just(Jwt.withTokenValue(token).header("alg", "none").subject("user")
                            .claim("realm_access", Map.of("roles", List.of(token.split("\\."))))
                            .build());
        }
    }

    @Autowired
    private WebTestClient client;

    @ParameterizedTest
    @CsvSource({
            "GET, /api/v1/cities, CITIZEN, 503",
            "GET, /api/v1/cities, EMPLOYEE, 503",
            "POST, /api/v1/cities, CITIZEN, 403",
            "POST, /api/v1/cities, ADMIN, 503",
            "GET, /api/v1/complaints, CITIZEN, 503",
            "GET, /api/v1/complaints/1, ADMIN, 503",
            "GET, /api/v1/complaints, EMPLOYEE, 403",
            "GET, /ms1/api/v1/complaints, EMPLOYEE, 403",
            "GET, /api/v1/tasks, CITIZEN, 403",
            "GET, /api/v1/tasks, EMPLOYEE, 503",
            "GET, /api/v1/maintenance, ADMIN, 503",
            "GET, /api/v1/overtime, CITIZEN, 403",
            "GET, /api/v1/overtime, EMPLOYEE, 503",
            "POST, /api/v1/recommendations/employees, EMPLOYEE, 403",
            "POST, /api/v1/recommendations/employees, ADMIN, 503",
            // A staff account that also holds the default CITIZEN role counts as staff only
            "GET, /api/v1/citizens/me, CITIZEN.ADMIN, 403",
            "GET, /api/v1/tasks, CITIZEN.EMPLOYEE, 503",
            "GET, /api/v1/complaints, offline_access, 403",
            "GET, /ms1/actuator/prometheus, ADMIN, 403",
    })
    void eachRoleReachesOnlyItsOwnAreas(String method, String path, String roles, int expected) {
        client.method(HttpMethod.valueOf(method)).uri(path)
                .headers(headers -> headers.setBearerAuth(roles))
                .exchange()
                .expectStatus().isEqualTo(expected);
    }

    @Test
    void missingOrForgedTokenIsRejected() {
        client.get().uri("/api/v1/cities").exchange().expectStatus().isUnauthorized();
        client.get().uri("/api/v1/cities").headers(headers -> headers.setBearerAuth("forged"))
                .exchange().expectStatus().isUnauthorized();
    }

    @Test
    void healthAndServiceHelloNeedNoToken() {
        client.get().uri("/actuator/health").exchange().expectStatus().isOk();
        client.get().uri("/ms2/hello").exchange().expectStatus().isEqualTo(503);
    }
}
