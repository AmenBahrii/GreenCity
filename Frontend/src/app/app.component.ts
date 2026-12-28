import { Component, inject } from '@angular/core';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { areas } from './app.routes';
import { AuthService } from './core/auth/auth.service';

@Component({
  selector: 'app-root',
  standalone: true,
  imports: [RouterOutlet, RouterLink, RouterLinkActive],
  template: `
    <header class="topbar">
      <a class="brand" routerLink="/">GreenCity</a>
      <nav aria-label="Main">
        @for (area of menu; track area.path) {
          <a [routerLink]="'/' + area.path" routerLinkActive="active">{{ area.label }}</a>
        }
      </nav>
      <div class="account">
        @if (auth.loggedIn) {
          <span>{{ auth.name }}</span>
          <button type="button" (click)="auth.logout()">Log out</button>
        } @else if (auth.available) {
          <button type="button" (click)="auth.login()">Log in</button>
        }
      </div>
    </header>
    <main><router-outlet /></main>
  `,
})
export class AppComponent {
  readonly auth = inject(AuthService);
  readonly menu = areas.filter((area) => this.auth.hasAnyRole(area.roles));
}
