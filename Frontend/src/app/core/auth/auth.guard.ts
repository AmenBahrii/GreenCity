import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { AuthService, Role } from './auth.service';

/** Sends visitors to Keycloak, and signed-in users without one of these roles back home. */
export const requireRole = (...roles: Role[]): CanActivateFn => (_route, state) => {
  const auth = inject(AuthService);
  const home = inject(Router).createUrlTree(['/']);
  if (auth.loggedIn) {
    return auth.hasAnyRole(roles) || home;
  }
  if (!auth.available) {
    return home;
  }
  void auth.login(state.url);
  return false;
};
