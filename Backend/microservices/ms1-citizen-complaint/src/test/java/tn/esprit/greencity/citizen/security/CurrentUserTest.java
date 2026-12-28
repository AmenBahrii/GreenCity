package tn.esprit.greencity.citizen.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import tn.esprit.greencity.citizen.exception.ForbiddenException;
import tn.esprit.greencity.citizen.exception.UnauthorizedException;
import tn.esprit.greencity.citizen.security.CurrentUser.Identity;
import tn.esprit.greencity.citizen.security.CurrentUser.Role;

class CurrentUserTest {

    private final CurrentUser currentUser = new CurrentUser();

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private void signIn(String userId, Long cityId, String... roles) {
        SecurityContextHolder.getContext()
                .setAuthentication(new JwtAuthenticationToken(TestTokens.token(userId, cityId, roles)));
    }

    @Test
    void readsUserRoleAndCityFromTheToken() {
        signIn("admin-1", 7L, "offline_access", "ADMIN");

        assertThat(currentUser.requireIdentity()).isEqualTo(new Identity("admin-1", Role.ADMIN, 7L));
    }

    @Test
    void staffRoleWinsOverTheDefaultCitizenRole() {
        signIn("admin-1", 7L, "CITIZEN", "ADMIN");
        assertThat(currentUser.requireIdentity().role()).isEqualTo(Role.ADMIN);

        signIn("employee-1", null, "CITIZEN", "EMPLOYEE");
        assertThat(currentUser.requireIdentity().role()).isEqualTo(Role.EMPLOYEE);
    }

    @Test
    void rejectsMissingTokenAndUnknownRole() {
        assertThatThrownBy(currentUser::requireIdentity).isInstanceOf(UnauthorizedException.class);

        signIn("user-1", null, "offline_access");
        assertThatThrownBy(currentUser::requireIdentity).isInstanceOf(ForbiddenException.class);
    }

    @Test
    void requireRoleAcceptsAnyOfTheGivenRoles() {
        signIn("user-1", null, "CITIZEN");

        assertThat(currentUser.requireRole(Role.CITIZEN, Role.ADMIN).userId()).isEqualTo("user-1");
        assertThatThrownBy(() -> currentUser.requireRole(Role.ADMIN)).isInstanceOf(ForbiddenException.class);
    }

    @Test
    void adminIsLimitedToTheirCity() {
        signIn("admin-1", 1L, "ADMIN");
        assertThat(currentUser.requireAdminOf(1L).userId()).isEqualTo("admin-1");
        assertThatThrownBy(() -> currentUser.requireAdminOf(2L)).isInstanceOf(ForbiddenException.class);

        signIn("admin-2", null, "ADMIN");
        assertThatThrownBy(() -> currentUser.requireAdminOf(1L)).isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> currentUser.requireAdminOf(null)).isInstanceOf(ForbiddenException.class);

        signIn("citizen-1", 1L, "CITIZEN");
        assertThatThrownBy(() -> currentUser.requireAdminOf(1L)).isInstanceOf(ForbiddenException.class);
    }

    @Test
    void ownerOrAdminOfTheCity() {
        signIn("owner-1", null, "CITIZEN");
        assertThat(currentUser.requireOwnerOrAdminOf("owner-1", 1L).userId()).isEqualTo("owner-1");

        signIn("admin-1", 1L, "ADMIN");
        assertThat(currentUser.requireOwnerOrAdminOf("owner-1", 1L).isAdmin()).isTrue();
        assertThatThrownBy(() -> currentUser.requireOwnerOrAdminOf("owner-1", 2L))
                .isInstanceOf(ForbiddenException.class);

        signIn("other-2", null, "CITIZEN");
        assertThatThrownBy(() -> currentUser.requireOwnerOrAdminOf("owner-1", 1L))
                .isInstanceOf(ForbiddenException.class);
    }

    @Test
    void onlyTheOwnerPassesRequireOwner() {
        signIn("admin-1", 1L, "ADMIN");
        assertThatThrownBy(() -> currentUser.requireOwner("owner-1")).isInstanceOf(ForbiddenException.class);
    }
}
