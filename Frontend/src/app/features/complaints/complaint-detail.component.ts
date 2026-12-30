import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { ApiService, errorText } from '../../core/api/api.service';
import { ComplaintDetail, PRIORITIES, Page, Task } from '../../core/api/models';
import { AuthService } from '../../core/auth/auth.service';
import { BadgeComponent } from '../../shared/badge.component';
import { FileComponent } from '../../shared/file.component';
import { HistoryComponent } from '../../shared/history.component';
import { LabelPipe } from '../../shared/label.pipe';

const pause = (ms: number) => new Promise((resolve) => setTimeout(resolve, ms));

@Component({
  selector: 'app-complaint-detail',
  standalone: true,
  imports: [FormsModule, RouterLink, BadgeComponent, FileComponent, HistoryComponent, LabelPipe],
  template: `
    <a routerLink="/complaints">← Complaints</a>
    @if (message()) { <p role="status">{{ message() }}</p> }
    @if (error()) { <p role="alert">{{ error() }}</p> }
    @if (complaint(); as c) {
      <h1>{{ c.title }}</h1>
      <p class="badges"><app-badge [value]="c.status" /> <app-badge [value]="c.priority" />
        {{ c.category | label }}, {{ c.city.name }}</p>
      <p class="text">{{ c.description }}</p>
      <p><a [href]="'https://www.openstreetmap.org/?mlat=' + c.latitude + '&mlon=' + c.longitude + '#map=17/' + c.latitude + '/' + c.longitude"
        target="_blank" rel="noopener noreferrer">See the place on a map</a></p>

      @if (c.attachments.length) {
        <div class="photos">
          @for (a of c.attachments; track a.id) {
            <figure>
              <app-file [fileUrl]="a.fileUrl" />
              @if (canEdit()) {
                <button type="button" class="secondary" [disabled]="busy()" (click)="removePhoto(a.id)">Remove</button>
              }
            </figure>
          }
        </div>
      }

      @if (canEdit()) {
        <div class="actions">
          <a class="button secondary" [routerLink]="['/complaints', c.id, 'edit']">Edit</a>
          <label class="button secondary">Add a photo
            <input #photo class="hidden" type="file" accept="image/jpeg,image/png,application/pdf"
              (change)="addPhoto(photo)" />
          </label>
          <button type="button" class="danger" [disabled]="busy()" (click)="remove()">Delete this complaint</button>
        </div>
      }

      @if (isAdmin && c.status === 'SUBMITTED') {
        <div class="actions">
          <button type="button" class="secondary" [disabled]="busy()" (click)="review()">Start the review</button>
        </div>
        <small>Optional. It tells the citizen that you are looking at it, and they can no longer change it.</small>
      }
      @if (isAdmin && (c.status === 'SUBMITTED' || c.status === 'UNDER_REVIEW')) {
        <div class="columns">
          <form class="card" (ngSubmit)="validate()">
            <h2>Validate</h2>
            <label>Priority
              <select name="priority" [(ngModel)]="priority">
                @for (p of priorities; track p) { <option [value]="p">{{ p | label }}</option> }
              </select>
            </label>
            <button type="submit" [disabled]="busy()">Validate and create the task</button>
          </form>
          <form class="card" (ngSubmit)="reject()">
            <h2>Reject</h2>
            <label>Reason, shown to the citizen
              <textarea name="reason" [(ngModel)]="reason" maxlength="500" rows="2"></textarea>
            </label>
            <button type="submit" class="danger" [disabled]="busy() || !reason.trim()">Reject</button>
          </form>
        </div>
      } @else if (isAdmin && c.status !== 'REJECTED') {
        <div class="actions"><button type="button" [disabled]="busy()" (click)="openTask()">Open its task</button></div>
      }

      <app-history [entries]="c.history" />
    }
  `,
})
export class ComplaintDetailComponent {
  private readonly api = inject(ApiService);
  private readonly router = inject(Router);
  private readonly path = `/complaints/${inject(ActivatedRoute).snapshot.paramMap.get('id')}`;
  private readonly role = inject(AuthService).role;

  readonly isAdmin = this.role === 'ADMIN';
  readonly priorities = PRIORITIES;
  readonly complaint = signal<ComplaintDetail | null>(null);
  readonly message = signal<string>(history.state?.message ?? '');
  readonly error = signal('');
  readonly busy = signal(false);
  readonly canEdit = () => this.role === 'CITIZEN' && this.complaint()?.status === 'SUBMITTED';
  priority = 'MEDIUM';
  reason = '';

  constructor() {
    void this.run(() => this.load());
  }

  addPhoto(input: HTMLInputElement): Promise<void> {
    const file = input.files?.[0];
    input.value = '';
    return this.run(async () => {
      if (file) {
        await this.api.upload(`${this.path}/attachments`, file);
        await this.load();
      }
    });
  }

  removePhoto(id: number): Promise<void> {
    return this.run(async () => {
      await this.api.delete(`${this.path}/attachments/${id}`);
      await this.load();
    });
  }

  remove(): Promise<void> {
    return this.run(async () => {
      if (confirm('Delete this complaint and its photos?')) {
        await this.api.delete(this.path);
        await this.router.navigate(['/complaints']);
      }
    });
  }

  review(): Promise<void> {
    return this.run(async () => {
      this.complaint.set(await this.api.put<ComplaintDetail>(`${this.path}/review`, {}));
    });
  }

  validate(): Promise<void> {
    return this.run(async () => {
      this.complaint.set(await this.api.put<ComplaintDetail>(`${this.path}/validate`, { priority: this.priority }));
      this.message.set('Validated. The task is being created…');
      await this.goToTask();
    });
  }

  reject(): Promise<void> {
    return this.run(async () => {
      this.complaint.set(await this.api.put<ComplaintDetail>(`${this.path}/reject`, { reason: this.reason }));
    });
  }

  openTask(): Promise<void> {
    return this.run(() => this.goToTask());
  }

  /** Field operations creates the task from an event, usually within a second. */
  private async goToTask(): Promise<void> {
    for (let attempt = 0; attempt < 8; attempt++) {
      const page = await this.api.get<Page<Task>>('/tasks', { complaintId: this.complaint()!.id });
      if (page.content.length) {
        await this.router.navigate(['/operations', page.content[0].id]);
        return;
      }
      await pause(1000);
    }
    this.message.set('The complaint is validated, but its task is not there yet. Open it again in a moment.');
  }

  private async load(): Promise<void> {
    const complaint = await this.api.get<ComplaintDetail>(this.path);
    this.complaint.set(complaint);
    this.priority = complaint.priority;
  }

  private async run(action: () => Promise<void>): Promise<void> {
    this.busy.set(true);
    this.error.set('');
    try {
      await action();
    } catch (error) {
      this.error.set(errorText(error));
    } finally {
      this.busy.set(false);
    }
  }
}
