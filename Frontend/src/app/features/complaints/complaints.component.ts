import { DatePipe } from '@angular/common';
import { Component, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { ApiService, errorText } from '../../core/api/api.service';
import { COMPLAINT_STATUSES, Complaint, Page } from '../../core/api/models';
import { AuthService } from '../../core/auth/auth.service';
import { BadgeComponent } from '../../shared/badge.component';
import { LabelPipe } from '../../shared/label.pipe';
import { PagerComponent } from '../../shared/pager.component';

/** A citizen sees their own complaints, an administrator those of the city. */
@Component({
  selector: 'app-complaints',
  standalone: true,
  imports: [RouterLink, DatePipe, BadgeComponent, LabelPipe, PagerComponent],
  template: `
    <div class="heading">
      <h1>{{ isCitizen ? 'My complaints' : 'Complaints' }}</h1>
      @if (isCitizen) { <a class="button" routerLink="/complaints/new">Report a problem</a> }
    </div>
    <label class="filter">Status
      <select #status (change)="filter(status.value)">
        <option value="">All</option>
        @for (s of statuses; track s) { <option [value]="s">{{ s | label }}</option> }
      </select>
    </label>
    @if (error()) { <p role="alert">{{ error() }}</p> }
    @if (page(); as p) {
      @if (p.content.length) {
        <div class="table"><table>
          <thead><tr><th>Problem</th><th>Status</th><th>Category</th><th>Priority</th><th>Sent</th></tr></thead>
          <tbody>
            @for (c of p.content; track c.id) {
              <tr>
                <td><a [routerLink]="['/complaints', c.id]">{{ c.title }}</a></td>
                <td><app-badge [value]="c.status" /></td>
                <td>{{ c.category | label }}</td>
                <td><app-badge [value]="c.priority" /></td>
                <td>{{ c.createdAt | date: 'd MMM y' }}</td>
              </tr>
            }
          </tbody>
        </table></div>
        <app-pager [page]="p" (go)="load($event)" />
      } @else {
        <p class="muted">No complaint here.</p>
      }
    }
  `,
})
export class ComplaintsComponent {
  private readonly api = inject(ApiService);
  readonly isCitizen = inject(AuthService).role === 'CITIZEN';
  readonly statuses = COMPLAINT_STATUSES;
  readonly page = signal<Page<Complaint> | null>(null);
  readonly error = signal('');
  private status = '';

  constructor() {
    void this.load(0);
  }

  filter(status: string): void {
    this.status = status;
    void this.load(0);
  }

  async load(page: number): Promise<void> {
    try {
      this.page.set(await this.api.get('/complaints', { page, ...(this.status && { status: this.status }) }));
      this.error.set('');
    } catch (error) {
      this.error.set(errorText(error));
    }
  }
}
