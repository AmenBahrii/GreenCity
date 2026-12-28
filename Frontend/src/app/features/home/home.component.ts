import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { environment } from '../../../environments/environment';
import { AuthService } from '../../core/auth/auth.service';

interface City {
  id: number;
  name: string;
}

const ROLE_LABELS = { ADMIN: 'Administrator', EMPLOYEE: 'Employee', CITIZEN: 'Citizen' };

@Component({
  selector: 'app-home',
  standalone: true,
  template: `
    @if (!auth.available) {
      <h1>GreenCity</h1>
      <p role="alert">The login service is not answering. Check that Keycloak is running, then reload this page.</p>
    } @else if (!auth.loggedIn) {
      <h1>Report a problem in your city</h1>
      <p>Full bins, damaged trees, illegal dumping: tell your municipality and follow what happens next.</p>
      <div class="actions">
        <button type="button" (click)="auth.login()">Log in</button>
        <button type="button" class="secondary" (click)="auth.register()">Create a citizen account</button>
      </div>
    } @else {
      <h1>Welcome, {{ auth.name }}</h1>
      <p>{{ roleLabel }}{{ city() ? ', ' + city()?.name : '' }}</p>

      @if (auth.role === 'ADMIN' && auth.cityId === null) {
        <p role="alert">No city is assigned to this account yet. Set its <code>city_id</code> in the Keycloak console.</p>
      }

      @if (auth.role === 'CITIZEN' && cities().length) {
        <form class="card" (submit)="saveCity($event, choice.value)">
          <label for="city">{{ city() ? 'Your city' : 'Choose your city to start reporting problems' }}</label>
          <select id="city" #choice>
            @for (c of cities(); track c.id) {
              <option [value]="c.id" [selected]="c.id === city()?.id">{{ c.name }}</option>
            }
          </select>
          <button type="submit">Save city</button>
        </form>
      }
      @if (message()) { <p role="status">{{ message() }}</p> }
    }
  `,
})
export class HomeComponent {
  readonly auth = inject(AuthService);
  private readonly http = inject(HttpClient);

  readonly city = signal<City | null>(null);
  readonly cities = signal<City[]>([]);
  readonly message = signal('');
  readonly roleLabel = this.auth.role ? ROLE_LABELS[this.auth.role] : 'This account has no GreenCity role';

  constructor() {
    if (this.auth.role) {
      void this.load();
    }
  }

  async saveCity(event: Event, cityId: string): Promise<void> {
    event.preventDefault();
    try {
      const profile = await firstValueFrom(
        this.http.put<{ city: City }>(`${environment.apiBaseUrl}/citizens/me`, { cityId: Number(cityId) }),
      );
      this.city.set(profile.city);
      this.message.set('City saved.');
    } catch {
      this.message.set('Your city could not be saved. Try again in a moment.');
    }
  }

  private async load(): Promise<void> {
    try {
      const api = environment.apiBaseUrl;
      if (this.auth.role === 'CITIZEN') {
        this.cities.set(await firstValueFrom(this.http.get<City[]>(`${api}/cities`)));
        const profile = await firstValueFrom(this.http.get<{ city: City }>(`${api}/citizens/me`));
        this.city.set(profile.city);
      } else if (this.auth.cityId !== null) {
        this.city.set(await firstValueFrom(this.http.get<City>(`${api}/cities/${this.auth.cityId}`)));
      }
    } catch (error) {
      // 404: a new citizen who has not chosen a city yet, or a city_id that does not exist
      if ((error as HttpErrorResponse).status !== 404) {
        this.message.set('The server is not answering. Reload the page in a moment.');
      } else if (this.auth.role === 'ADMIN') {
        this.message.set('The city assigned to this account does not exist.');
      }
    }
  }
}
