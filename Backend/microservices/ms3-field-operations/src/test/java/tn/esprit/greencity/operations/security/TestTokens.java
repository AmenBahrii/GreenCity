package tn.esprit.greencity.operations.security;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;

import java.util.List;
import java.util.Map;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/** Requests signed in as one of the three roles, with the same claims as a real Keycloak token. */
public final class TestTokens {

    private TestTokens() {
    }

    public static RequestPostProcessor citizen(String userId) {
        return jwt().jwt(token(userId, null, "CITIZEN"));
    }

    public static RequestPostProcessor employee(String userId) {
        return jwt().jwt(token(userId, null, "EMPLOYEE"));
    }

    public static RequestPostProcessor admin(String userId, Long cityId) {
        return jwt().jwt(token(userId, cityId, "ADMIN"));
    }

    public static RequestPostProcessor adminWithoutCity(String userId) {
        return admin(userId, null);
    }

    static Jwt token(String userId, Long cityId, String... roles) {
        Jwt.Builder builder = Jwt.withTokenValue("token").header("alg", "none")
                .subject(userId)
                .claim("realm_access", Map.of("roles", List.of(roles)));
        if (cityId != null) {
            builder.claim("city_id", cityId);
        }
        return builder.build();
    }
}
