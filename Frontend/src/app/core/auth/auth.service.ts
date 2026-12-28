import { Injectable } from '@angular/core';
import Keycloak from 'keycloak-js';
import { environment } from '../../../environments/environment';

export type Role = 'ADMIN' | 'EMPLOYEE' | 'CITIZEN';

/** Strongest first: Keycloak gives every new account CITIZEN, so staff accounts can hold two roles. */
const ROLES: Role[] = ['ADMIN', 'EMPLOYEE', 'CITIZEN'];

@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly keycloak = new Keycloak(environment.keycloak);

  /** False when Keycloak did not answer at start-up. */
  available = true;

  /** Runs before the first screen: finds out whether the user already has a Keycloak session. */
  async init(): Promise<void> {
    try {
      await this.keycloak.init({
        onLoad: 'check-sso',
        pkceMethod: 'S256',
        silentCheckSsoRedirectUri: `${location.origin}/silent-check-sso.html`,
        checkLoginIframe: false,
      });
    } catch {
      this.available = false;
    }
  }

  get loggedIn(): boolean {
    return this.keycloak.authenticated ?? false;
  }

  get name(): string {
    const token = this.keycloak.tokenParsed;
    return token?.['name'] ?? token?.['preferred_username'] ?? '';
  }

  get role(): Role | null {
    return ROLES.find((role) => this.keycloak.hasRealmRole(role)) ?? null;
  }

  /** The only city an administrator manages. */
  get cityId(): number | null {
    return this.keycloak.tokenParsed?.['city_id'] ?? null;
  }

  hasAnyRole(roles: Role[]): boolean {
    return this.role !== null && roles.includes(this.role);
  }

  login(returnTo = '/'): Promise<void> {
    return this.keycloak.login({ redirectUri: location.origin + returnTo });
  }

  register(): Promise<void> {
    return this.keycloak.register({ redirectUri: `${location.origin}/` });
  }

  logout(): Promise<void> {
    return this.keycloak.logout({ redirectUri: `${location.origin}/` });
  }

  /** A token valid for at least 30 more seconds, or null when nobody is signed in. */
  async getToken(): Promise<string | null> {
    if (!this.loggedIn) {
      return null;
    }
    try {
      await this.keycloak.updateToken(30);
      return this.keycloak.token ?? null;
    } catch {
      // The Keycloak session has ended
      await this.login(location.pathname + location.search);
      return null;
    }
  }
}
