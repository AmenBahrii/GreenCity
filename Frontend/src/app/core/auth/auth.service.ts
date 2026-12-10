import { Injectable } from '@angular/core';

@Injectable({ providedIn: 'root' })
export class AuthService {
  getToken(): string | null {
    return localStorage.getItem('kc_token');
  }
  hasRole(role: string): boolean {
    const roles = JSON.parse(localStorage.getItem('kc_roles') ?? '[]') as string[];
    return roles.includes(role);
  }
}
