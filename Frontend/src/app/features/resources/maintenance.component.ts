import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Equipment, Maintenance, Vehicle } from '../../core/api/models';
import { BadgeComponent } from '../../shared/badge.component';
import { Screen, today } from '../../shared/screen';
import { TabsComponent } from '../../shared/tabs.component';

@Component({
  selector: 'app-maintenance',
  standalone: true,
  imports: [FormsModule, DatePipe, DecimalPipe, BadgeComponent, TabsComponent],
  template: `
    <app-tabs area="resources" />
    <h1>Maintenance</h1>
    <p>A vehicle or equipment cannot be reserved while its maintenance is in progress.</p>
    @if (error()) { <p role="alert">{{ error() }}</p> }
    <div class="table"><table>
      <thead><tr><th>Resource</th><th>Status</th><th>Work</th><th>Date</th><th>Cost</th><th>Actions</th></tr></thead>
      <tbody>
        @for (m of rows(); track m.id) {
          <tr>
            <td>{{ m.resourceLabel }}</td>
            <td><app-badge [value]="m.status" /></td>
            <td>{{ m.description }}</td>
            <td class="nowrap">{{ m.maintenanceDate | date: 'd MMM y' }}</td>
            <td>{{ m.cost === null ? '' : (m.cost | number: '1.0-3') + ' DT' }}</td>
            <td>
              <div class="buttons">
                @if (m.status === 'PLANNED') {
                  <button type="button" [disabled]="busy()" (click)="change(m, 'IN_PROGRESS')">Start</button>
                } @else if (m.status === 'IN_PROGRESS') {
                  <input #cost class="count" type="number" min="0" step="any" placeholder="Cost" [attr.aria-label]="'Cost for ' + m.resourceLabel" />
                  <button type="button" [disabled]="busy()" (click)="change(m, 'COMPLETED', cost.value)">Finish</button>
                }
                @if (m.status === 'PLANNED' || m.status === 'IN_PROGRESS') {
                  <button type="button" class="danger" [disabled]="busy()" (click)="change(m, 'CANCELLED')">Cancel</button>
                }
              </div>
            </td>
          </tr>
        } @empty { <tr><td colspan="6" class="muted">{{ busy() ? 'Loading…' : error() ? 'Not available.' : 'No maintenance yet.' }}</td></tr> }
      </tbody>
    </table></div>

    <form class="card" #form="ngForm" (ngSubmit)="plan()">
      <h2>Plan a maintenance</h2>
      <label>Vehicle or equipment
        <select name="resource" [(ngModel)]="fresh.resource" required>
          <option value="" disabled>Choose…</option>
          @for (v of vehicles(); track v.id) { <option [value]="'VEHICLE ' + v.id">{{ v.brand }} {{ v.model }} ({{ v.registrationNumber }})</option> }
          @for (e of equipment(); track e.id) { <option [value]="'EQUIPMENT ' + e.id">{{ e.name }}</option> }
        </select>
      </label>
      <label>Work to do <input name="description" [(ngModel)]="fresh.description" required maxlength="500" /></label>
      <label>Date <input type="date" name="date" [(ngModel)]="fresh.maintenanceDate" required /></label>
      <button type="submit" [disabled]="form.invalid || busy()">Plan</button>
    </form>
  `,
})
export class MaintenanceComponent extends Screen {
  readonly rows = signal<Maintenance[]>([]);
  readonly vehicles = signal<Vehicle[]>([]);
  readonly equipment = signal<Equipment[]>([]);
  fresh = emptyPlan();

  constructor() {
    super();
    void this.run(async () => {
      await this.load();
      this.vehicles.set(await this.api.get('/vehicles'));
      this.equipment.set(await this.api.get('/equipment'));
    });
  }

  plan(): Promise<void> {
    const [resourceType, resourceId] = this.fresh.resource.split(' ');
    return this.run(async () => {
      await this.api.post('/maintenance', {
        resourceType, resourceId: Number(resourceId),
        description: this.fresh.description, maintenanceDate: this.fresh.maintenanceDate,
      });
      this.fresh = emptyPlan();
      await this.load();
    });
  }

  change(maintenance: Maintenance, status: string, cost = ''): Promise<void> {
    return this.run(async () => {
      await this.api.patch(`/maintenance/${maintenance.id}`, { status, cost: cost === '' ? null : Number(cost) });
      await this.load();
    });
  }

  private async load(): Promise<void> {
    this.rows.set(await this.api.get('/maintenance'));
  }
}

function emptyPlan() {
  return { resource: '', description: '', maintenanceDate: today() };
}
