import { DatePipe } from '@angular/common';
import { Component, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { ApiService, errorText } from '../../core/api/api.service';
import { Page, TASK_STATUSES, Task } from '../../core/api/models';
import { AuthService } from '../../core/auth/auth.service';
import { BadgeComponent } from '../../shared/badge.component';
import { LabelPipe } from '../../shared/label.pipe';
import { PagerComponent } from '../../shared/pager.component';

/** An employee sees their own tasks, an administrator those of the city. */
@Component({
  selector: 'app-operations',
  standalone: true,
  imports: [RouterLink, DatePipe, BadgeComponent, LabelPipe, PagerComponent],
  template: `
    <div class="heading">
      <h1>{{ isAdmin ? 'Tasks' : 'My tasks' }}</h1>
      @if (isAdmin) { <a class="button" routerLink="/operations/new">Plan a task</a> }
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
          <thead><tr><th>Task</th><th>Status</th><th>Work</th><th>Priority</th><th>Deadline</th></tr></thead>
          <tbody>
            @for (t of p.content; track t.id) {
              <tr>
                <td><a [routerLink]="['/operations', t.id]">{{ t.title }}</a></td>
                <td><app-badge [value]="t.status" /></td>
                <td>{{ t.operationType | label }}</td>
                <td><app-badge [value]="t.priority" /></td>
                <td>{{ t.deadline | date: 'd MMM y, HH:mm' }}</td>
              </tr>
            }
          </tbody>
        </table></div>
        <app-pager [page]="p" (go)="load($event)" />
      } @else {
        <p class="muted">No task here.</p>
      }
    }
  `,
})
export class OperationsComponent {
  private readonly api = inject(ApiService);
  readonly isAdmin = inject(AuthService).role === 'ADMIN';
  readonly statuses = this.isAdmin ? TASK_STATUSES : TASK_STATUSES.slice(1);
  readonly page = signal<Page<Task> | null>(null);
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
      this.page.set(await this.api.get('/tasks', { page, ...(this.status && { status: this.status }) }));
      this.error.set('');
    } catch (error) {
      this.error.set(errorText(error));
    }
  }
}
