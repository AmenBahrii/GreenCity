import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, inject, signal } from '@angular/core';
import { Attendance, Employee } from '../../core/api/models';
import { AuthService } from '../../core/auth/auth.service';
import { BadgeComponent } from '../../shared/badge.component';
import { Screen, today } from '../../shared/screen';
import { TabsComponent } from '../../shared/tabs.component';

/** An employee checks in and out, an administrator sees who is there. */
@Component({
  selector: 'app-attendance',
  standalone: true,
  imports: [DatePipe, DecimalPipe, BadgeComponent, TabsComponent],
  template: `
    <app-tabs area="hr" [first]="isAdmin ? '' : 'My record'" />
    <h1>{{ isAdmin ? 'Attendance' : 'My attendance' }}</h1>
    @if (error()) { <p role="alert">{{ error() }}</p> }

    @if (isAdmin) {
      <label class="filter">Day <input type="date" #day [value]="date" (change)="showDay(day.value)" /></label>
    } @else if (me()) {
      <div class="card">
        @if (!current()) {
          <p>You have not checked in today.</p>
          <button type="button" [disabled]="busy()" (click)="check('in')">Check in</button>
        } @else if (!current()!.checkOut) {
          <p>You checked in at {{ time(current()!.checkIn) }}.</p>
          <button type="button" [disabled]="busy()" (click)="check('out')">Check out</button>
        } @else {
          <p>Your day is finished: {{ current()!.workedHours | number: '1.0-2' }} hours worked.</p>
        }
        <small>Working more than planned is sent to your administrator as overtime.</small>
      </div>
      <h2>Last days</h2>
    }

    @if (rows().length) {
      <div class="table"><table>
        <thead><tr><th>{{ isAdmin ? 'Employee' : 'Day' }}</th><th>Status</th><th>In</th><th>Out</th><th>Worked</th><th>Overtime</th></tr></thead>
        <tbody>
          @for (a of rows(); track a.employeeId + a.date) {
            <tr>
              <td class="nowrap">{{ isAdmin ? a.employeeName : (a.date | date: 'EEE d MMM y') }}</td>
              <td>@if (a.status) { <app-badge [value]="a.status" /> } @else { <span class="muted">Not checked in</span> }</td>
              <td>{{ time(a.checkIn) }}</td>
              <td>{{ time(a.checkOut) }}</td>
              <td>{{ a.workedHours === null ? '' : (a.workedHours | number: '1.0-2') + ' h' }}</td>
              <td>{{ a.overtimeHours ? (a.overtimeHours | number: '1.0-2') + ' h' : '' }}</td>
            </tr>
          }
        </tbody>
      </table></div>
    } @else if (loaded()) {
      <p class="muted">Nothing here yet.</p>
    }
  `,
})
export class AttendanceComponent extends Screen {
  readonly isAdmin = inject(AuthService).role === 'ADMIN';
  readonly me = signal<Employee | null>(null);
  readonly rows = signal<Attendance[]>([]);
  readonly loaded = signal(false);
  readonly current = () => this.rows().find((row) => row.date === today());
  date = today();

  constructor() {
    super();
    void this.run(async () => {
      if (!this.isAdmin) {
        this.me.set(await this.api.get('/employees/me'));
      }
      await this.load();
    });
  }

  time(value: string | null): string {
    return value?.slice(0, 5) ?? '';
  }

  showDay(date: string): Promise<void> {
    this.date = date;
    return this.run(() => this.load());
  }

  check(way: 'in' | 'out'): Promise<void> {
    return this.run(async () => {
      await this.api.post(`/employees/${this.me()!.id}/attendance/check-${way}`, {});
      await this.load();
    });
  }

  private async load(): Promise<void> {
    this.rows.set(this.isAdmin
      ? await this.api.get('/employees/attendance', this.date ? { date: this.date } : {})
      : await this.api.get(`/employees/${this.me()!.id}/attendance`));
    this.loaded.set(true);
  }
}
