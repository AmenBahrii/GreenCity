package tn.esprit.greencity.gateway;

import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.web.server.SecurityWebFilterChain;
import reactor.core.publisher.Mono;

/**
 * First check on every request: is the Keycloak token valid, and may this role use this area at all?
 * The finer rules (owner of the complaint, admin of the city) are checked by each service.
 */
@Configuration
@EnableWebFluxSecurity
public class SecurityConfig {

    private static final String CITIZEN = "CITIZEN";
    private static final String EMPLOYEE = "EMPLOYEE";
    private static final String ADMIN = "ADMIN";

    /** Strongest first: Keycloak gives every new account CITIZEN, so staff accounts can hold two roles. */
    private static final List<String> ROLES = List.of(ADMIN, EMPLOYEE, CITIZEN);

    @Bean
    SecurityWebFilterChain securityFilterChain(ServerHttpSecurity http) {
        return http
                .csrf(ServerHttpSecurity.CsrfSpec::disable)
                .authorizeExchange(auth -> auth
                        .pathMatchers("/actuator/health/**", "/actuator/info",
                                "/swagger-ui.html", "/swagger-ui/**", "/webjars/**", "/v3/api-docs/**",
                                "/*/hello", "/*/health", "/*/actuator/health/**",
                                "/*/v3/api-docs/**", "/*/openapi.json").permitAll()
                        .pathMatchers(HttpMethod.GET, api("cities")).authenticated()
                        .pathMatchers(api("cities")).hasRole(ADMIN)
                        .pathMatchers(api("citizens")).hasRole(CITIZEN)
                        .pathMatchers(api("complaints")).hasAnyRole(CITIZEN, ADMIN)
                        .pathMatchers(api("recommendations", "models")).hasRole(ADMIN)
                        .pathMatchers(api("employees", "leaves", "overtime", "specialties", "tasks", "vehicles", "bins",
                                "equipment", "stock", "reservations", "indicators", "maintenance"))
                                .hasAnyRole(EMPLOYEE, ADMIN)
                        .anyExchange().denyAll())
                .oauth2ResourceServer(oauth2 -> oauth2.jwt(jwt -> jwt.jwtAuthenticationConverter(this::authenticate)))
                .build();
    }

    /** Matches both /api/v1/x and the per-service form /ms1/api/v1/x used by Swagger. */
    private static String[] api(String... resources) {
        return Arrays.stream(resources)
                .flatMap(name -> Stream.of("/api/v1/" + name + "/**", "/*/api/v1/" + name + "/**"))
                .toArray(String[]::new);
    }

    private Mono<AbstractAuthenticationToken> authenticate(Jwt jwt) {
        Map<String, Object> realmAccess = jwt.getClaimAsMap("realm_access");
        Object granted = realmAccess == null ? null : realmAccess.get("roles");
        List<GrantedAuthority> authorities = ROLES.stream()
                .filter(role -> granted instanceof Collection<?> roles && roles.contains(role))
                .limit(1)
                .<GrantedAuthority>map(role -> new SimpleGrantedAuthority("ROLE_" + role))
                .toList();
        return Mono.just(new JwtAuthenticationToken(jwt, authorities));
    }
}
