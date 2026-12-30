import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, inject, signal } from '@angular/core';
import { Overtime } from '../../core/api/models';
import { AuthService } from '../../core/auth/auth.service';
import { BadgeComponent } from '../../shared/badge.component';
import { Screen } from '../../shared/screen';
import { TabsComponent } from '../../shared/tabs.component';

@Component({
  selector: 'app-overtime',
  standalone: true,
  imports: [DatePipe, DecimalPipe, BadgeComponent, TabsComponent],
  template: `
    <app-tabs area="hr" [first]="isAdmin ? '' : 'My record'" />
    <h1>{{ isAdmin ? 'Overtime' : 'My overtime' }}</h1>
    <p>{{ isAdmin
      ? 'Found when an employee checks out late. Once approved, it lowers their place in the suggestions for 30 days. Refused overtime is removed.'
      : 'Found when you check out after your planned hours. It counts once your administrator approves it.' }}</p>
    @if (error()) { <p role="alert">{{ error() }}</p> }
    @if (records(); as rows) {
      @if (rows.length) {
        <div class="table"><table>
          <thead><tr>@if (isAdmin) { <th>Employee</th> }<th>Day</th><th>Status</th><th>Hours</th><th>Reason</th>@if (isAdmin) { <th>Action</th> }</tr></thead>
          <tbody>
            @for (o of rows; track o.id) {
              <tr>
                @if (isAdmin) { <td class="nowrap">{{ o.employeeName }}</td> }
                <td class="nowrap">{{ o.date | date: 'd MMM y' }}</td>
                <td><app-badge [value]="o.approved ? 'APPROVED' : 'PENDING'" /></td>
                <td>{{ o.hours | number: '1.0-2' }}</td>
                <td>{{ o.reason }}</td>
                @if (isAdmin) {
                  <td>
                    @if (!o.approved) {
                      <div class="buttons">
                        <button type="button" [disabled]="busy()" (click)="decide(o, true)">Approve</button>
                        <button type="button" class="danger" [disabled]="busy()" (click)="decide(o, false)">Refuse</button>
                      </div>
                    }
                  </td>
                }
              </tr>
            }
          </tbody>
        </table></div>
      } @else {
        <p class="muted">No overtime.</p>
      }
    }
  `,
})
export class OvertimeComponent extends Screen {
  readonly isAdmin = inject(AuthService).role === 'ADMIN';
  readonly records = signal<Overtime[] | null>(null);

  constructor() {
    super();
    void this.run(() => this.load());
  }

  decide(record: Overtime, approved: boolean): Promise<void> {
    return this.run(async () => {
      await this.api.put(`/overtime/${record.id}/decision`, { approved });
      await this.load();
    });
  }

  private async load(): Promise<void> {
    const all = await this.api.get<Overtime[]>('/overtime');
    // What waits for a decision comes first
    this.records.set(all.sort((a, b) => Number(a.approved) - Number(b.approved)));
  }
}
