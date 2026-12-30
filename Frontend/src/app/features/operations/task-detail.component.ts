import { DatePipe } from '@angular/common';
import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { ApiService, errorText } from '../../core/api/api.service';
import { Employee, Reservation, TaskDetail } from '../../core/api/models';
import { AuthService } from '../../core/auth/auth.service';
import { BadgeComponent } from '../../shared/badge.component';
import { FileComponent } from '../../shared/file.component';
import { HistoryComponent } from '../../shared/history.component';
import { LabelPipe } from '../../shared/label.pipe';
import { AssignTaskComponent } from './assign-task.component';
import { RecordWorkComponent } from './record-work.component';

@Component({
  selector: 'app-task-detail',
  standalone: true,
  imports: [
    FormsModule, RouterLink, DatePipe, AssignTaskComponent, BadgeComponent, FileComponent, HistoryComponent, LabelPipe,
    RecordWorkComponent,
  ],
  template: `
    <a routerLink="/operations">← Tasks</a>
    @if (error()) { <p role="alert">{{ error() }}</p> }
    @if (task(); as t) {
      <h1>{{ t.title }}</h1>
      <p class="badges"><app-badge [value]="t.status" /> <app-badge [value]="t.priority" /> {{ t.operationType | label }}</p>
      <p class="text">{{ t.description }}</p>
      <p>
        Deadline: {{ t.deadline | date: 'd MMM y, HH:mm' }}
        @if (t.latitude !== null) {
          · <a [href]="'https://www.openstreetmap.org/?mlat=' + t.latitude + '&mlon=' + t.longitude + '#map=17/' + t.latitude + '/' + t.longitude"
            target="_blank" rel="noopener noreferrer">See the place on a map</a>
        }
        @if (isAdmin && t.complaintId) { · <a [routerLink]="['/complaints', t.complaintId]">See the complaint</a> }
      </p>
      @if (employee(); as e) { <p>Assigned to <strong>{{ e.firstName }} {{ e.lastName }}</strong></p> }
      @if (reserved().length) {
        <p>Reserved: @for (r of reserved(); track r.id) { {{ r.quantity > 1 ? r.quantity + ' × ' : '' }}{{ r.label }}{{ $last ? '' : ', ' }} }</p>
      }

      @if (isAdmin && (t.status === 'PENDING_ASSIGNMENT' || t.status === 'PENDING_RESOURCES')) {
        <app-assign-task [task]="t" (saved)="show($event)" />
      }

      @if (!isAdmin) {
        @switch (t.status) {
          @case ('PENDING_RESOURCES') { <p role="status">You can start once the vehicle or equipment is reserved.</p> }
          @case ('ASSIGNED') {
            <div class="actions">
              <button type="button" [disabled]="busy()" (click)="changeStatus('IN_PROGRESS')">Start the work</button>
            </div>
          }
          @case ('IN_PROGRESS') {
            <app-record-work [task]="t" (saved)="show($event)" />
            <div class="card">
              <h2>Prove the work</h2>
              <p>Add a photo of the finished work, then send it for verification.</p>
              <label>Kind of file
                <select [(ngModel)]="evidenceType">
                  <option value="BEFORE_PHOTO">Photo before</option>
                  <option value="AFTER_PHOTO">Photo after</option>
                  <option value="DOCUMENT">Document</option>
                </select>
              </label>
              <label class="button secondary">Add the file
                <input #file class="hidden" type="file" accept="image/jpeg,image/png,application/pdf"
                  (change)="addEvidence(file)" />
              </label>
              <button type="button" [disabled]="busy() || !hasAfterPhoto(t)" (click)="changeStatus('PENDING_VERIFICATION')">
                Send for verification
              </button>
            </div>
          }
          @case ('PENDING_VERIFICATION') { <p role="status">Sent. An administrator will check your work.</p> }
        }
      }

      @if (t.operations.length) {
        <h2>Work done</h2>
        <div class="table"><table>
          <thead><tr><th>Work</th><th>Quantity</th><th>Material used</th><th>Notes</th><th>Recorded</th></tr></thead>
          <tbody>
            @for (o of t.operations; track o.id) {
              <tr>
                <td>{{ o.operationType | label }}</td><td>{{ o.quantity }} {{ o.unit }}</td>
                <td>{{ o.materialsUsed }}</td><td>{{ o.notes }}</td><td>{{ o.performedAt | date: 'd MMM, HH:mm' }}</td>
              </tr>
            }
          </tbody>
        </table></div>
      }

      @if (t.evidence.length) {
        <h2>Evidence</h2>
        <div class="photos">
          @for (e of t.evidence; track e.id) {
            <figure>
              <app-file [fileUrl]="e.fileUrl" [label]="(e.evidenceType | label) + ' the work'" />
              <figcaption>{{ e.evidenceType | label }}, {{ e.uploadedAt | date: 'd MMM, HH:mm' }}</figcaption>
            </figure>
          }
        </div>
      }

      @if (isAdmin && t.status === 'PENDING_VERIFICATION') {
        <div class="card">
          <h2>Verify the work</h2>
          <label>Comment, needed to send it back
            <textarea [(ngModel)]="comment" maxlength="500" rows="2"></textarea>
          </label>
          <div class="actions">
            <button type="button" [disabled]="busy()" (click)="verify(true)">Approve</button>
            <button type="button" class="danger" [disabled]="busy() || !comment.trim()" (click)="verify(false)">Send back</button>
          </div>
        </div>
      }

      @if (isAdmin && t.status !== 'COMPLETED' && t.status !== 'CANCELLED') {
        <details>
          <summary>Change hands or cancel</summary>
          <div class="card">
            <label>Reason{{ t.complaintId ? '. If you cancel, the citizen reads it' : '' }}
              <textarea [(ngModel)]="reason" maxlength="500" rows="2"></textarea>
            </label>
            <div class="actions">
              @if (t.assignment && t.status !== 'PENDING_VERIFICATION') {
                <button type="button" class="secondary" [disabled]="busy() || !reason.trim()" (click)="stop('unassign')">
                  Give to somebody else
                </button>
              }
              <button type="button" class="danger" [disabled]="busy() || !reason.trim()" (click)="stop('cancel')">Cancel the task</button>
            </div>
          </div>
        </details>
      }

      <app-history [entries]="t.history" />
    }
  `,
})
export class TaskDetailComponent {
  private readonly api = inject(ApiService);
  private readonly path = `/tasks/${inject(ActivatedRoute).snapshot.paramMap.get('id')}`;

  readonly isAdmin = inject(AuthService).role === 'ADMIN';
  readonly task = signal<TaskDetail | null>(null);
  readonly employee = signal<Employee | null>(null);
  readonly reserved = signal<Reservation[]>([]);
  readonly error = signal('');
  readonly busy = signal(false);
  evidenceType = 'AFTER_PHOTO';
  comment = '';
  reason = '';

  /** The resources whose names were already asked for. */
  private held = '[]';

  constructor() {
    void this.run(() => this.api.get(this.path));
  }

  hasAfterPhoto(task: TaskDetail): boolean {
    return task.evidence.some((e) => e.evidenceType === 'AFTER_PHOTO');
  }

  changeStatus(status: string): Promise<void> {
    return this.run(() => this.api.patch(`${this.path}/status`, { status }));
  }

  async addEvidence(input: HTMLInputElement): Promise<void> {
    const file = input.files?.[0];
    input.value = '';
    if (file) {
      await this.run(() => this.api.upload(`${this.path}/evidence`, file, { evidenceType: this.evidenceType }));
    }
  }

  verify(approved: boolean): Promise<void> {
    return this.run(() => this.api.put(`${this.path}/verify`, { approved, comment: this.comment }));
  }

  /** "unassign" keeps the task for another employee, "cancel" ends it. */
  stop(how: 'unassign' | 'cancel'): Promise<void> {
    return this.run(async () => {
      const task = await this.api.put<TaskDetail>(`${this.path}/${how}`, { reason: this.reason });
      this.reason = '';
      return task;
    });
  }

  /** The names come from other services: the page stays useful when one of them is down. */
  show(task: TaskDetail): void {
    this.task.set(task);
    const employeeId = task.assignment?.employeeId;
    if (employeeId !== this.employee()?.id) {
      this.employee.set(null);
      if (this.isAdmin && employeeId) {
        this.api.get<Employee>(`/employees/${employeeId}`).then((e) => this.employee.set(e), () => undefined);
      }
    }
    const held = JSON.stringify(task.resources);
    if (held !== this.held) {
      this.held = held;
      this.reserved.set([]);
      if (task.resources.length) {
        this.api.get<Reservation[]>('/reservations', { taskId: task.id }).then((r) => this.reserved.set(r), () => undefined);
      }
    }
  }

  private async run(action: () => Promise<TaskDetail>): Promise<void> {
    this.busy.set(true);
    this.error.set('');
    try {
      this.show(await action());
    } catch (error) {
      this.error.set(errorText(error));
    } finally {
      this.busy.set(false);
    }
  }
}
