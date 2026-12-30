import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ApiService, errorText } from '../../core/api/api.service';
import { Equipment, Vehicle } from '../../core/api/models';
import { BadgeComponent } from '../../shared/badge.component';
import { LabelPipe } from '../../shared/label.pipe';
import { TabsComponent } from '../../shared/tabs.component';

@Component({
  selector: 'app-resources',
  standalone: true,
  imports: [FormsModule, BadgeComponent, LabelPipe, TabsComponent],
  template: `
    <app-tabs area="resources" />
    <h1>Resources</h1>
    @if (error()) { <p role="alert">{{ error() }}</p> }

    <h2>Vehicles</h2>
    <div class="table"><table>
      <thead><tr><th>Registration</th><th>Vehicle</th><th>Type</th><th>Status</th><th>Change status</th></tr></thead>
      <tbody>
        @for (v of vehicles(); track v.id) {
          <tr>
            <td>{{ v.registrationNumber }}</td>
            <td>{{ v.brand }} {{ v.model }}</td>
            <td>{{ v.type | label }}{{ v.capacity ? ', ' + v.capacity + ' kg' : '' }}</td>
            <td><app-badge [value]="v.status" /></td>
            <td>
              <select #status [attr.aria-label]="'Status of ' + v.registrationNumber" (change)="changeStatus('vehicles', v.id, status.value)">
                @for (s of statuses; track s) { <option [value]="s" [selected]="s === v.status">{{ s | label }}</option> }
              </select>
            </td>
          </tr>
        }
      </tbody>
    </table></div>

    <h2>Equipment</h2>
    <div class="table"><table>
      <thead><tr><th>Name</th><th>Category</th><th>Quantity</th><th>Status</th><th>Change status</th></tr></thead>
      <tbody>
        @for (e of equipment(); track e.id) {
          <tr>
            <td>{{ e.name }}</td>
            <td>{{ e.category }}</td>
            <td>{{ e.quantity }}</td>
            <td><app-badge [value]="e.condition" /></td>
            <td>
              <select #condition [attr.aria-label]="'Status of ' + e.name" (change)="changeStatus('equipment', e.id, condition.value)">
                @for (s of statuses; track s) { <option [value]="s" [selected]="s === e.condition">{{ s | label }}</option> }
              </select>
            </td>
          </tr>
        }
      </tbody>
    </table></div>

    <div class="columns">
      <form class="card" #vehicle="ngForm" (ngSubmit)="addVehicle()">
        <h2>Add a vehicle</h2>
        <label>Registration number <input name="number" [(ngModel)]="newVehicle.registrationNumber" required maxlength="30" /></label>
        <label>Type
          <select name="type" [(ngModel)]="newVehicle.type">
            @for (t of types; track t) { <option [value]="t">{{ t | label }}</option> }
          </select>
        </label>
        <div class="row">
          <label>Brand <input name="brand" [(ngModel)]="newVehicle.brand" required maxlength="60" /></label>
          <label>Model <input name="model" [(ngModel)]="newVehicle.model" required maxlength="60" /></label>
        </div>
        <label>Capacity in kg <input type="number" name="capacity" [(ngModel)]="newVehicle.capacity" min="1" /></label>
        <button type="submit" [disabled]="vehicle.invalid">Add</button>
      </form>
      <form class="card" #tool="ngForm" (ngSubmit)="addEquipment()">
        <h2>Add equipment</h2>
        <label>Name <input name="name" [(ngModel)]="newEquipment.name" required maxlength="80" /></label>
        <label>Category <input name="category" [(ngModel)]="newEquipment.category" required maxlength="60" /></label>
        <label>Quantity <input type="number" name="quantity" [(ngModel)]="newEquipment.quantity" required min="1" /></label>
        <button type="submit" [disabled]="tool.invalid">Add</button>
      </form>
    </div>
  `,
})
export class ResourcesComponent {
  private readonly api = inject(ApiService);
  readonly types = ['TRUCK', 'VAN', 'PICKUP', 'SWEEPER', 'CRANE'];
  // Whether a vehicle is reserved depends on the period, so it is not set by hand
  readonly statuses = ['AVAILABLE', 'MAINTENANCE', 'OUT_OF_SERVICE'];
  readonly vehicles = signal<Vehicle[]>([]);
  readonly equipment = signal<Equipment[]>([]);
  readonly error = signal('');
  newVehicle = emptyVehicle();
  newEquipment = emptyEquipment();

  constructor() {
    void this.run(async () => undefined);
  }

  addVehicle(): Promise<void> {
    return this.run(async () => {
      await this.api.post('/vehicles', this.newVehicle);
      this.newVehicle = emptyVehicle();
    });
  }

  addEquipment(): Promise<void> {
    return this.run(async () => {
      await this.api.post('/equipment', this.newEquipment);
      this.newEquipment = emptyEquipment();
    });
  }

  changeStatus(kind: 'vehicles' | 'equipment', id: number, status: string): Promise<void> {
    return this.run(() => this.api.patch(`/${kind}/${id}/status`, { status }));
  }

  private async run(action: () => Promise<unknown>): Promise<void> {
    this.error.set('');
    try {
      await action();
      this.vehicles.set(await this.api.get('/vehicles'));
      this.equipment.set(await this.api.get('/equipment'));
    } catch (error) {
      this.error.set(errorText(error));
    }
  }
}

function emptyVehicle() {
  return { registrationNumber: '', type: 'TRUCK', brand: '', model: '', capacity: null as number | null };
}

function emptyEquipment() {
  return { name: '', category: '', quantity: 1 };
}
