import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ApiService, errorText } from '../../core/api/api.service';
import { Employee, Specialty } from '../../core/api/models';
import { AuthService } from '../../core/auth/auth.service';
import { BadgeComponent } from '../../shared/badge.component';
import { LabelPipe } from '../../shared/label.pipe';
import { TabsComponent } from '../../shared/tabs.component';
import { EmployeeCardComponent } from './employee-card.component';

const DAYS = ['MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY', 'SATURDAY', 'SUNDAY'];

/** An employee sees their own record, an administrator manages the employees of the city. */
@Component({
  selector: 'app-hr',
  standalone: true,
  imports: [FormsModule, BadgeComponent, LabelPipe, EmployeeCardComponent, TabsComponent],
  template: `
    <app-tabs area="hr" [first]="isAdmin ? '' : 'My record'" />
    <h1>{{ isAdmin ? 'Employees' : 'My record' }}</h1>
    @if (error()) { <p role="alert">{{ error() }}</p> }

    @if (!isAdmin && selected(); as me) { <app-employee-card [employee]="me" /> }

    @if (isAdmin) {
      <div class="table"><table>
        <thead><tr><th>Name</th><th>Specialties</th><th>Status</th><th>Account</th></tr></thead>
        <tbody>
          @for (e of employees(); track e.id) {
            <tr>
              <td><button type="button" class="link" (click)="selected.set(e)">{{ e.firstName }} {{ e.lastName }}</button></td>
              <td>{{ names(e) }}</td>
              <td><app-badge [value]="e.employmentStatus" /></td>
              <td>{{ e.accountLinked ? 'Linked' : 'Not signed in yet' }}</td>
            </tr>
          }
        </tbody>
      </table></div>

      @if (selected(); as e) {
        <app-employee-card [employee]="e" />
        <div class="columns">
          <form class="card" #skill="ngForm" (ngSubmit)="add('specialties', newSkill)">
            <h2>Add a specialty</h2>
            <label>Specialty
              <select name="specialty" [(ngModel)]="newSkill.specialtyId" required>
                @for (s of specialties(); track s.id) { <option [ngValue]="s.id">{{ s.name }}</option> }
              </select>
            </label>
            <label>Level
              <select name="level" [(ngModel)]="newSkill.experienceLevel">
                @for (l of levels; track l) { <option [value]="l">{{ l | label }}</option> }
              </select>
            </label>
            <label class="choice"><input type="checkbox" name="certified" [(ngModel)]="newSkill.certified" /> Certified</label>
            <button type="submit" [disabled]="skill.invalid">Add</button>
          </form>
          <form class="card" #shift="ngForm" (ngSubmit)="add('schedules', newShift)">
            <h2>Add working hours</h2>
            <label>Day
              <select name="day" [(ngModel)]="newShift.workingDay">
                @for (d of days; track d) { <option [value]="d">{{ d | label }}</option> }
              </select>
            </label>
            <div class="row">
              <label>From <input type="time" name="from" [(ngModel)]="newShift.startTime" required /></label>
              <label>To <input type="time" name="to" [(ngModel)]="newShift.endTime" required /></label>
            </div>
            <label>Break, in minutes
              <input type="number" name="break" [(ngModel)]="newShift.breakDuration" required min="0" />
            </label>
            <button type="submit" [disabled]="shift.invalid">Add</button>
          </form>
          <form class="card" (ngSubmit)="changeStatus(status.value)">
            <h2>Employment status</h2>
            <select #status aria-label="Employment status">
              @for (s of statuses; track s) { <option [value]="s" [selected]="s === e.employmentStatus">{{ s | label }}</option> }
            </select>
            <button type="submit">Save</button>
          </form>
        </div>
      }

      <form class="card" #form="ngForm" (ngSubmit)="create()">
        <h2>Register an employee</h2>
        <div class="row">
          <label>First name <input name="firstName" [(ngModel)]="fresh.firstName" required maxlength="80" /></label>
          <label>Last name <input name="lastName" [(ngModel)]="fresh.lastName" required maxlength="80" /></label>
        </div>
        <label>Email, the same as their login account
          <input type="email" name="email" [(ngModel)]="fresh.email" required email maxlength="160" />
        </label>
        <label>Phone <input name="phone" [(ngModel)]="fresh.phone" maxlength="30" /></label>
        <label>Hired on <input type="date" name="hireDate" [(ngModel)]="fresh.hireDate" required /></label>
        <button type="submit" [disabled]="form.invalid">Register</button>
      </form>
    }
  `,
})
export class HrComponent {
  private readonly api = inject(ApiService);
  readonly isAdmin = inject(AuthService).role === 'ADMIN';
  readonly days = DAYS;
  readonly levels = ['JUNIOR', 'INTERMEDIATE', 'SENIOR'];
  readonly statuses = ['ACTIVE', 'ON_LEAVE', 'SUSPENDED', 'TERMINATED'];

  readonly employees = signal<Employee[]>([]);
  readonly specialties = signal<Specialty[]>([]);
  readonly selected = signal<Employee | null>(null);
  readonly error = signal('');

  newSkill = { specialtyId: null as number | null, experienceLevel: 'JUNIOR', certified: false };
  newShift = { workingDay: 'MONDAY', startTime: '08:00', endTime: '16:00', breakDuration: 60 };
  fresh = { firstName: '', lastName: '', email: '', phone: '', hireDate: '' };

  constructor() {
    void this.run(async () => {
      if (this.isAdmin) {
        await this.reload();
        this.specialties.set(await this.api.get('/specialties'));
      } else {
        this.selected.set(await this.api.get('/employees/me'));
      }
    });
  }

  names(employee: Employee): string {
    return employee.specialties.map((s) => s.name).join(', ');
  }

  create(): Promise<void> {
    return this.save(async () => {
      const employee = await this.api.post<Employee>('/employees', this.fresh);
      this.fresh = { firstName: '', lastName: '', email: '', phone: '', hireDate: '' };
      return employee;
    });
  }

  add(what: 'specialties' | 'schedules', body: object): Promise<void> {
    return this.save(() => this.api.post(`/employees/${this.selected()!.id}/${what}`, body));
  }

  changeStatus(status: string): Promise<void> {
    return this.save(() => this.api.patch(`/employees/${this.selected()!.id}/status`, { status }));
  }

  private save(action: () => Promise<Employee>): Promise<void> {
    return this.run(async () => {
      this.selected.set(await action());
      await this.reload();
    });
  }

  private async reload(): Promise<void> {
    this.employees.set(await this.api.get('/employees'));
  }

  private async run(action: () => Promise<void>): Promise<void> {
    this.error.set('');
    try {
      await action();
    } catch (error) {
      this.error.set(errorText(error));
    }
  }
}
