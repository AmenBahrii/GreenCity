import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { City } from '../../core/api/models';
import { AuthService } from '../../core/auth/auth.service';
import { Screen } from '../../shared/screen';

@Component({
  selector: 'app-city',
  standalone: true,
  imports: [FormsModule],
  template: `
    <h1>City</h1>
    @if (message()) { <p role="status">{{ message() }}</p> }
    @if (error()) { <p role="alert">{{ error() }}</p> }
    <div class="columns">
      @if (loaded()) {
        <form class="card" #form="ngForm" (ngSubmit)="save()">
          <h2>Your city</h2>
          <label>Name <input name="name" [(ngModel)]="mine.name" required maxlength="120" /></label>
          <label>Region <input name="region" [(ngModel)]="mine.region" required maxlength="120" /></label>
          <label>Address of the town hall <input name="address" [(ngModel)]="mine.address" required maxlength="255" /></label>
          <label>Postal code <input name="postalCode" [(ngModel)]="mine.postalCode" required maxlength="20" /></label>
          <button type="submit" [disabled]="form.invalid || busy()">Save</button>
        </form>
      }
      <form class="card" #other="ngForm" (ngSubmit)="register()">
        <h2>Register another city</h2>
        <label>Name <input name="name" [(ngModel)]="fresh.name" required maxlength="120" /></label>
        <label>Region <input name="region" [(ngModel)]="fresh.region" required maxlength="120" /></label>
        <label>Address of the town hall <input name="address" [(ngModel)]="fresh.address" required maxlength="255" /></label>
        <label>Postal code <input name="postalCode" [(ngModel)]="fresh.postalCode" required maxlength="20" /></label>
        <button type="submit" [disabled]="other.invalid || busy()">Register</button>
        <small>Its administrator is the account whose <code>city_id</code> in Keycloak is the number of the new city.</small>
      </form>
    </div>
  `,
})
export class CityComponent extends Screen {
  private readonly cityId = inject(AuthService).cityId;
  readonly loaded = signal(false);
  readonly message = signal('');
  mine = emptyCity();
  fresh = emptyCity();

  constructor() {
    super();
    if (this.cityId !== null) {
      void this.run(async () => {
        this.keep(await this.api.get(`/cities/${this.cityId}`));
        this.loaded.set(true);
      });
    }
  }

  save(): Promise<void> {
    this.message.set('');
    return this.run(async () => {
      this.keep(await this.api.put(`/cities/${this.cityId}`, this.mine));
      this.message.set('Saved.');
    });
  }

  register(): Promise<void> {
    this.message.set('');
    return this.run(async () => {
      const city = await this.api.post<City>('/cities', this.fresh);
      this.fresh = emptyCity();
      this.message.set(`${city.name} is registered with the number ${city.id}.`);
    });
  }

  private keep({ name, region, address, postalCode }: City): void {
    this.mine = { name, region, address, postalCode };
  }
}

function emptyCity() {
  return { name: '', region: '', address: '', postalCode: '' };
}
