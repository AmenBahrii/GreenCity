package tn.esprit.greencity.citizen.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import tn.esprit.greencity.citizen.exception.ForbiddenException;
import tn.esprit.greencity.citizen.exception.UnauthorizedException;
import tn.esprit.greencity.citizen.security.CurrentUser.Identity;
import tn.esprit.greencity.citizen.security.CurrentUser.Role;

class CurrentUserTest {

    private final CurrentUser currentUser = new CurrentUser();

    @AfterEach
    void tearDown() {
        RequestContextHolder.resetRequestAttributes();
    }

    private void setHeaders(String userId, String role) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        if (userId != null) {
            request.addHeader(CurrentUser.HEADER_USER_ID, userId);
        }
        if (role != null) {
            request.addHeader(CurrentUser.HEADER_USER_ROLE, role);
        }
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
    }

    @Test
    void returnsIdentityForValidCitizenHeaders() {
        setHeaders("user-123", "CITIZEN");

        Identity identity = currentUser.requireIdentity();

        assertThat(identity.userId()).isEqualTo("user-123");
        assertThat(identity.role()).isEqualTo(Role.CITIZEN);
        assertThat(identity.isCitizen()).isTrue();
        assertThat(identity.isAdmin()).isFalse();
    }

    @Test
    void trimsAndAcceptsCaseInsensitiveAdminRole() {
        setHeaders("  admin-1  ", "  admin ");

        Identity identity = currentUser.requireIdentity();

        assertThat(identity.userId()).isEqualTo("admin-1");
        assertThat(identity.role()).isEqualTo(Role.ADMIN);
        assertThat(identity.isAdmin()).isTrue();
    }

    @Test
    void throwsUnauthorizedWhenUserIdMissing() {
        setHeaders(null, "CITIZEN");

        assertThatThrownBy(currentUser::requireIdentity)
                .isInstanceOf(UnauthorizedException.class)
                .hasMessageContaining(CurrentUser.HEADER_USER_ID);
    }

    @Test
    void throwsUnauthorizedWhenUserIdBlank() {
        setHeaders("   ", "CITIZEN");

        assertThatThrownBy(currentUser::requireIdentity)
                .isInstanceOf(UnauthorizedException.class);
    }

    @Test
    void throwsUnauthorizedWhenRoleMissing() {
        setHeaders("user-123", null);

        assertThatThrownBy(currentUser::requireIdentity)
                .isInstanceOf(UnauthorizedException.class)
                .hasMessageContaining(CurrentUser.HEADER_USER_ROLE);
    }

    @Test
    void throwsForbiddenWhenRoleInvalid() {
        setHeaders("user-123", "EMPLOYEE");

        assertThatThrownBy(currentUser::requireIdentity)
                .isInstanceOf(ForbiddenException.class)
                .hasMessageContaining("EMPLOYEE");
    }

    @Test
    void requireRoleRejectsMismatchWithForbidden() {
        setHeaders("user-123", "CITIZEN");

        assertThatThrownBy(() -> currentUser.requireRole(Role.ADMIN))
                .isInstanceOf(ForbiddenException.class);
    }

    @Test
    void requireOwnerOrAdminAllowsOwnerAndAdminAndRejectsOtherCitizen() {
        setHeaders("owner-1", "CITIZEN");
        assertThat(currentUser.requireOwnerOrAdmin("owner-1").userId()).isEqualTo("owner-1");

        setHeaders("admin-1", "ADMIN");
        assertThat(currentUser.requireOwnerOrAdmin("owner-1").isAdmin()).isTrue();

        setHeaders("other-2", "CITIZEN");
        assertThatThrownBy(() -> currentUser.requireOwnerOrAdmin("owner-1"))
                .isInstanceOf(ForbiddenException.class);
    }

    @Test
    void requireOwnerRejectsAdminWhoIsNotOwner() {
        setHeaders("admin-1", "ADMIN");

        assertThatThrownBy(() -> currentUser.requireOwner("owner-1"))
                .isInstanceOf(ForbiddenException.class);
    }

    @Test
    void throwsUnauthorizedWhenNoRequestContext() {
        assertThatThrownBy(currentUser::requireIdentity)
                .isInstanceOf(UnauthorizedException.class);
    }
}
