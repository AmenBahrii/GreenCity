import { DatePipe } from '@angular/common';
import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Leave } from '../../core/api/models';
import { AuthService } from '../../core/auth/auth.service';
import { BadgeComponent } from '../../shared/badge.component';
import { Screen, today } from '../../shared/screen';
import { TabsComponent } from '../../shared/tabs.component';

/** An employee asks for leave, an administrator decides. */
@Component({
  selector: 'app-leave',
  standalone: true,
  imports: [FormsModule, DatePipe, BadgeComponent, TabsComponent],
  template: `
    <app-tabs area="hr" [first]="isAdmin ? '' : 'My record'" />
    <h1>{{ isAdmin ? 'Leave requests' : 'My leave' }}</h1>
    @if (isAdmin) { <p>Somebody on approved leave is not suggested for tasks on those days.</p> }
    @if (error()) { <p role="alert">{{ error() }}</p> }

    @if (leaves(); as rows) {
      @if (rows.length) {
        <div class="table"><table>
          <thead><tr>@if (isAdmin) { <th>Employee</th> }<th>Days</th><th>Status</th><th>Reason</th><th>Action</th></tr></thead>
          <tbody>
            @for (l of rows; track l.id) {
              <tr>
                @if (isAdmin) { <td class="nowrap">{{ l.employeeName }}</td> }
                <td>{{ l.startDate | date: 'd MMM y' }}{{ l.endDate === l.startDate ? '' : ' to ' + (l.endDate | date: 'd MMM y') }}</td>
                <td><app-badge [value]="l.status" /></td>
                <td>{{ l.reason }}</td>
                <td>
                  @if (isAdmin && l.status === 'PENDING') {
                    <div class="buttons">
                      <button type="button" [disabled]="busy()" (click)="change(l, 'decision', { approved: true })">Approve</button>
                      <button type="button" class="danger" [disabled]="busy()" (click)="change(l, 'decision', { approved: false })">Reject</button>
                    </div>
                  } @else if (canCancel(l)) {
                    <button type="button" class="secondary" [disabled]="busy()" (click)="change(l, 'cancel', {})">Cancel</button>
                  }
                </td>
              </tr>
            }
          </tbody>
        </table></div>
      } @else {
        <p class="muted">No request yet.</p>
      }
    }

    @if (!isAdmin) {
      <form class="card" #form="ngForm" (ngSubmit)="ask()">
        <h2>Ask for leave</h2>
        <div class="row">
          <label>First day <input type="date" name="start" [(ngModel)]="request.startDate" [min]="today" required /></label>
          <label>Last day <input type="date" name="end" [(ngModel)]="request.endDate" [min]="request.startDate" required /></label>
        </div>
        <label>Reason <input name="reason" [(ngModel)]="request.reason" required maxlength="300" /></label>
        <button type="submit" [disabled]="form.invalid || busy()">Send</button>
      </form>
    }
  `,
})
export class LeaveComponent extends Screen {
  readonly isAdmin = inject(AuthService).role === 'ADMIN';
  readonly leaves = signal<Leave[] | null>(null);
  readonly today = today();
  request = { startDate: '', endDate: '', reason: '' };

  constructor() {
    super();
    void this.run(() => this.load());
  }

  canCancel(leave: Leave): boolean {
    return !this.isAdmin && (leave.status === 'PENDING' || (leave.status === 'APPROVED' && leave.startDate > this.today));
  }

  ask(): Promise<void> {
    return this.run(async () => {
      await this.api.post('/leaves', this.request);
      this.request = { startDate: '', endDate: '', reason: '' };
      await this.load();
    });
  }

  change(leave: Leave, action: 'decision' | 'cancel', body: object): Promise<void> {
    return this.run(async () => {
      await this.api.put(`/leaves/${leave.id}/${action}`, body);
      await this.load();
    });
  }

  private async load(): Promise<void> {
    const all = await this.api.get<Leave[]>('/leaves');
    // What waits for a decision comes first
    this.leaves.set(all.sort((a, b) => Number(b.status === 'PENDING') - Number(a.status === 'PENDING')));
  }
}
