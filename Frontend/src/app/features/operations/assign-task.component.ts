import { Component, OnInit, inject, input, output, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ApiService, errorText, isNotFound } from '../../core/api/api.service';
import {
  ComplaintDetail, Employee, Equipment, Recommendation, ResourceChoice, TaskDetail, Vehicle,
} from '../../core/api/models';

/**
 * Choosing the employee, the period and the resources of a task. A task that already has its employee
 * but waits for resources only shows the second half.
 */
@Component({
  selector: 'app-assign-task',
  standalone: true,
  imports: [FormsModule],
  template: `
    <form class="card wide" #form="ngForm" (ngSubmit)="save()">
      @if (waiting) {
        <h2>Reserve the resources</h2>
        <p>The employee is assigned, but the vehicles and equipment could not be reserved. Try again, or change the choice.</p>
      } @else {
        <h2>Assign an employee</h2>
        @if (recommendation(); as r) {
          @if (r.warning) {
            <p role="status">{{ r.warning }}.</p>
            <button type="button" class="secondary" [disabled]="busy()" (click)="suggest()">Ask for suggestions again</button>
          }
          @for (c of r.candidates; track c.employeeId) {
            <label class="choice">
              <input type="radio" name="employee" [value]="c.employeeId" [(ngModel)]="employeeId" required />
              <span><strong>{{ c.rank }}. {{ c.employeeName }}</strong> <span class="score">{{ c.totalScore }}/100</span>
                <small>{{ c.explanation }}</small></span>
            </label>
          }
        } @else if (!task().complaintId) {
          <p>Suggestions exist only for complaints, so choose somebody yourself.</p>
        } @else if (suggestionsError()) {
          <p role="status">No suggestions: {{ suggestionsError() }} You can still choose somebody yourself.</p>
          <button type="button" class="secondary" [disabled]="busy()" (click)="suggest()">Ask for suggestions again</button>
        } @else {
          <p class="muted">Looking for suggestions…</p>
        }
        <label>{{ recommendation()?.candidates?.length ? 'Or somebody else' : 'Employee' }}
          <select name="other" [(ngModel)]="employeeId" required>
            <option [ngValue]="null" disabled>Choose…</option>
            @for (e of employees(); track e.id) { <option [ngValue]="e.id">{{ e.firstName }} {{ e.lastName }}</option> }
          </select>
        </label>
        @if (needsReason()) {
          <label>Why not the first suggestion?
            <input name="reason" [(ngModel)]="reason" required maxlength="500" />
          </label>
        }
      }

      <div class="row">
        <label>Start <input type="datetime-local" name="start" [(ngModel)]="start" required (change)="loadResources()" /></label>
        <label>Deadline <input type="datetime-local" name="end" [(ngModel)]="deadline" required (change)="loadResources()" /></label>
      </div>

      <fieldset>
        <legend>Vehicles and equipment for this period (optional)</legend>
        @if (resourcesError()) {
          <p role="status">{{ resourcesError() }} You can assign the employee now and reserve later.</p>
        }
        @for (v of vehicles(); track v.id) {
          <label class="choice">
            <input type="checkbox" [name]="'v' + v.id" [(ngModel)]="chosenVehicles[v.id]"
              [disabled]="!v.freeForPeriod && !held(v)" />
            <span>{{ v.brand }} {{ v.model }} ({{ v.registrationNumber }}){{ held(v) ? ', chosen for this task' : v.freeForPeriod ? '' : ', not free' }}</span>
          </label>
        }
        @for (e of equipment(); track e.id) {
          <label class="choice">
            <input type="number" class="count" [name]="'e' + e.id" [(ngModel)]="chosenEquipment[e.id]" min="0"
              [max]="e.quantity" placeholder="0" />
            <span>{{ e.name }}, {{ e.freeForPeriod }} of {{ e.quantity }} free</span>
          </label>
        }
      </fieldset>

      <button type="submit" [disabled]="form.invalid || busy()">
        {{ busy() ? 'Saving…' : waiting ? 'Reserve' : 'Assign' }}
      </button>
      @if (waiting) {
        <button type="button" class="secondary" [disabled]="busy()" (click)="save(true)">Continue without resources</button>
      }
      @if (error()) { <p role="alert">{{ error() }}</p> }
    </form>
  `,
})
export class AssignTaskComponent implements OnInit {
  private readonly api = inject(ApiService);
  readonly task = input.required<TaskDetail>();
  readonly saved = output<TaskDetail>();

  readonly recommendation = signal<Recommendation | null>(null);
  readonly suggestionsError = signal('');
  readonly employees = signal<Employee[]>([]);
  readonly vehicles = signal<Vehicle[]>([]);
  readonly equipment = signal<Equipment[]>([]);
  readonly resourcesError = signal('');
  readonly error = signal('');
  readonly busy = signal(false);

  waiting = false;
  employeeId: number | null = null;
  reason = '';
  start = '';
  deadline = '';
  chosenVehicles: Record<number, boolean> = {};
  chosenEquipment: Record<number, number | null> = {};

  ngOnInit(): void {
    const task = this.task();
    this.waiting = task.status === 'PENDING_RESOURCES';
    this.start = task.startDate?.slice(0, 16) ?? nextHour();
    this.deadline = task.deadline.slice(0, 16);
    for (const r of task.resources) {
      if (r.resourceType === 'VEHICLE') {
        this.chosenVehicles[r.resourceId] = true;
      } else {
        this.chosenEquipment[r.resourceId] = r.quantity;
      }
    }
    void this.loadResources();
    if (!this.waiting) {
      void this.loadEmployees();
      if (task.complaintId) {
        void this.loadRecommendation();
      }
    }
  }

  /** Chosen for a former employee, or while the resources service was down. */
  held(vehicle: Vehicle): boolean {
    return this.task().resources.some((r) => r.resourceType === 'VEHICLE' && r.resourceId === vehicle.id);
  }

  needsReason(): boolean {
    const first = this.recommendation()?.candidates[0];
    return !!first && this.employeeId !== null && this.employeeId !== first.employeeId;
  }

  /** Asks again, for example after the recommendation service was down during the validation. */
  async suggest(): Promise<void> {
    this.suggestionsError.set('');
    try {
      const { id, category, priority, city } = await this.api.get<ComplaintDetail>(`/complaints/${this.task().complaintId}`);
      this.setRecommendation(await this.api.post('/recommendations/employees', {
        complaintId: id, problemCategory: category, priority, cityId: city.id,
      }));
    } catch (error) {
      this.suggestionsError.set(sentence(errorText(error)));
    }
  }

  async loadResources(): Promise<void> {
    if (!this.start || !this.deadline) {
      return;
    }
    const period = { from: this.start, to: this.deadline };
    try {
      const [vehicles, equipment] = await Promise.all([
        this.api.get<Vehicle[]>('/vehicles', period), this.api.get<Equipment[]>('/equipment', period),
      ]);
      this.vehicles.set(vehicles);
      this.equipment.set(equipment);
      this.resourcesError.set('');
    } catch (error) {
      this.resourcesError.set(sentence(errorText(error)));
    }
  }

  async save(withoutResources = false): Promise<void> {
    this.busy.set(true);
    this.error.set('');
    const plan = {
      startDate: this.start, deadline: this.deadline, resources: withoutResources ? [] : this.chosenResources(),
    };
    try {
      const path = `/tasks/${this.task().id}`;
      const task = this.waiting
        ? await this.api.put<TaskDetail>(`${path}/resources`, plan)
        : await this.api.post<TaskDetail>(`${path}/assign`, { employeeId: this.employeeId, ...plan });
      if (!this.waiting) {
        this.sendFeedback();
      }
      this.waiting = task.status === 'PENDING_RESOURCES';
      this.saved.emit(task);
    } catch (error) {
      this.error.set(errorText(error));
      void this.loadResources();
    } finally {
      this.busy.set(false);
    }
  }

  private chosenResources(): ResourceChoice[] {
    return [
      ...Object.entries(this.chosenVehicles).filter(([, chosen]) => chosen)
        .map(([id]) => ({ resourceType: 'VEHICLE' as const, resourceId: Number(id), quantity: 1 })),
      ...Object.entries(this.chosenEquipment).filter(([, quantity]) => quantity)
        .map(([id, quantity]) => ({ resourceType: 'EQUIPMENT' as const, resourceId: Number(id), quantity: quantity! })),
    ];
  }

  /** Useful for later statistics only, so a failure must not disturb the assignment. */
  private sendFeedback(): void {
    const id = this.recommendation()?.recommendationId;
    if (id) {
      this.api.post(`/recommendations/${id}/feedback`, {
        selectedEmployeeId: this.employeeId, overrideReason: this.needsReason() ? this.reason : null,
      }).catch(() => undefined);
    }
  }

  private async loadRecommendation(): Promise<void> {
    try {
      this.setRecommendation(await this.api.get(`/recommendations/${this.task().complaintId}`));
    } catch (error) {
      if (isNotFound(error)) {
        await this.suggest();
      } else {
        this.suggestionsError.set(sentence(errorText(error)));
      }
    }
  }

  private setRecommendation(recommendation: Recommendation): void {
    this.recommendation.set(recommendation);
    this.employeeId ??= recommendation.candidates[0]?.employeeId ?? null;
  }

  private async loadEmployees(): Promise<void> {
    try {
      const all = await this.api.get<Employee[]>('/employees');
      this.employees.set(all.filter((e) => e.employmentStatus === 'ACTIVE'));
    } catch (error) {
      this.error.set(errorText(error));
    }
  }
}

/** For a datetime-local field, in local time. */
function nextHour(): string {
  const date = new Date();
  date.setHours(date.getHours() + 1, 0, 0, 0);
  return new Date(date.getTime() - date.getTimezoneOffset() * 60_000).toISOString().slice(0, 16);
}

function sentence(text: string): string {
  return /[.!?]$/.test(text) ? text : `${text}.`;
}
