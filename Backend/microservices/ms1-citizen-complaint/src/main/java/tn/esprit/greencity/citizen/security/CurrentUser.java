package tn.esprit.greencity.citizen.security;

import java.util.Collection;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Stream;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import tn.esprit.greencity.citizen.exception.ForbiddenException;
import tn.esprit.greencity.citizen.exception.UnauthorizedException;

/**
 * The caller, read from the Keycloak token: "sub" is the user, "realm_access.roles" the role
 * and "city_id" the only city an ADMIN may manage.
 */
@Component
public class CurrentUser {

    /** Strongest first: Keycloak gives every new account CITIZEN, so staff accounts can hold two roles. */
    public enum Role {
        ADMIN,
        EMPLOYEE,
        CITIZEN
    }

    public record Identity(String userId, Role role, Long cityId) {
        public boolean isAdmin() {
            return role == Role.ADMIN;
        }

        public boolean isCitizen() {
            return role == Role.CITIZEN;
        }

        /** The city an ADMIN manages; an account without one manages nothing. */
        public Long requireCity() {
            if (cityId == null) {
                throw new ForbiddenException("Access denied: no city is assigned to this account");
            }
            return cityId;
        }
    }

    public Identity requireIdentity() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (!(authentication instanceof JwtAuthenticationToken token)) {
            throw new UnauthorizedException("A valid access token is required");
        }
        Jwt jwt = token.getToken();
        return new Identity(jwt.getSubject(), roleOf(jwt), cityOf(jwt));
    }

    public Identity requireRole(Role... allowed) {
        Identity identity = requireIdentity();
        if (Stream.of(allowed).noneMatch(role -> role == identity.role())) {
            throw new ForbiddenException("Access denied: requires role "
                    + String.join(" or ", Stream.of(allowed).map(Role::name).toList()));
        }
        return identity;
    }

    /** An ADMIN, and only for something that belongs to their own city. */
    public Identity requireAdminOf(Long cityId) {
        Identity identity = requireRole(Role.ADMIN);
        if (!Objects.equals(identity.requireCity(), cityId)) {
            throw new ForbiddenException("Access denied: this belongs to another city");
        }
        return identity;
    }

    public Identity requireOwnerOrAdminOf(String ownerUserId, Long cityId) {
        return requireIdentity().isAdmin() ? requireAdminOf(cityId) : requireOwner(ownerUserId);
    }

    public Identity requireOwner(String ownerUserId) {
        Identity identity = requireRole(Role.CITIZEN);
        if (!Objects.equals(identity.userId(), ownerUserId)) {
            throw new ForbiddenException("Access denied: you are not the owner of this resource");
        }
        return identity;
    }

    private static Role roleOf(Jwt jwt) {
        Map<String, Object> realmAccess = jwt.getClaimAsMap("realm_access");
        Object granted = realmAccess == null ? null : realmAccess.get("roles");
        return Stream.of(Role.values())
                .filter(role -> granted instanceof Collection<?> roles && roles.contains(role.name()))
                .findFirst()
                .orElseThrow(() -> new ForbiddenException("Access denied: this account has no GreenCity role"));
    }

    private static Long cityOf(Jwt jwt) {
        return jwt.getClaim("city_id") instanceof Number city ? city.longValue() : null;
    }
}
