package tn.esprit.greencity.citizen.security;

import jakarta.servlet.http.HttpServletRequest;
import java.util.Locale;
import java.util.Objects;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import tn.esprit.greencity.citizen.exception.ForbiddenException;
import tn.esprit.greencity.citizen.exception.UnauthorizedException;

/**
 * Temporary local-development identity resolver reading X-User-Id and X-User-Role headers.
 * Isolated in a single class so Phase 2 (Keycloak JWT) only replaces this implementation.
 */
@Component
public class CurrentUser {

    public static final String HEADER_USER_ID = "X-User-Id";
    public static final String HEADER_USER_ROLE = "X-User-Role";

    public enum Role {
        CITIZEN,
        ADMIN
    }

    public record Identity(String userId, Role role) {
        public boolean isAdmin() {
            return role == Role.ADMIN;
        }

        public boolean isCitizen() {
            return role == Role.CITIZEN;
        }
    }

    public Identity requireIdentity() {
        HttpServletRequest request = currentRequest();

        String userId = request.getHeader(HEADER_USER_ID);
        String rawRole = request.getHeader(HEADER_USER_ROLE);

        if (userId == null || userId.isBlank()) {
            throw new UnauthorizedException("Missing required header: " + HEADER_USER_ID);
        }
        if (rawRole == null || rawRole.isBlank()) {
            throw new UnauthorizedException("Missing required header: " + HEADER_USER_ROLE);
        }

        Role role = parseRole(rawRole);
        return new Identity(userId.trim(), role);
    }

    public String userId() {
        return requireIdentity().userId();
    }

    public Role role() {
        return requireIdentity().role();
    }

    public boolean isAdmin() {
        return requireIdentity().isAdmin();
    }

    public Identity requireRole(Role expected) {
        Identity identity = requireIdentity();
        if (identity.role() != expected) {
            throw new ForbiddenException("Access denied: requires role " + expected);
        }
        return identity;
    }

    public Identity requireOwnerOrAdmin(String ownerUserId) {
        Identity identity = requireIdentity();
        if (!identity.isAdmin() && !Objects.equals(identity.userId(), ownerUserId)) {
            throw new ForbiddenException("Access denied: you are not the owner of this resource");
        }
        return identity;
    }

    public Identity requireOwner(String ownerUserId) {
        Identity identity = requireIdentity();
        if (!Objects.equals(identity.userId(), ownerUserId)) {
            throw new ForbiddenException("Access denied: only the owner can perform this action");
        }
        return identity;
    }

    private Role parseRole(String rawRole) {
        try {
            return Role.valueOf(rawRole.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new ForbiddenException("Invalid role '" + rawRole.trim() + "'. Allowed values: CITIZEN, ADMIN");
        }
    }

    private HttpServletRequest currentRequest() {
        RequestAttributes attributes = RequestContextHolder.getRequestAttributes();
        if (attributes instanceof ServletRequestAttributes servletAttributes) {
            return servletAttributes.getRequest();
        }
        throw new UnauthorizedException("No active HTTP request context");
    }
}
