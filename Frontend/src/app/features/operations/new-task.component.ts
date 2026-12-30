import { Component, inject } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { OPERATION_TYPES, PRIORITIES, TaskDetail } from '../../core/api/models';
import { LabelPipe } from '../../shared/label.pipe';
import { Screen } from '../../shared/screen';

/** Work the city plans itself. The page of a full bin fills in the title and the place. */
@Component({
  selector: 'app-new-task',
  standalone: true,
  imports: [FormsModule, RouterLink, LabelPipe],
  template: `
    <a routerLink="/operations">← Tasks</a>
    <h1>Plan a task</h1>
    <p>For work nobody complained about. You choose the employee on the next page.</p>
    <form class="card" #form="ngForm" (ngSubmit)="save()">
      <label>Title <input name="title" [(ngModel)]="task.title" required maxlength="200" /></label>
      <label>What has to be done
        <textarea name="description" [(ngModel)]="task.description" required maxlength="2000" rows="3"></textarea>
      </label>
      <div class="row">
        <label>Kind of work
          <select name="type" [(ngModel)]="task.operationType">
            @for (t of types; track t) { <option [value]="t">{{ t | label }}</option> }
          </select>
        </label>
        <label>Priority
          <select name="priority" [(ngModel)]="task.priority">
            @for (p of priorities; track p) { <option [value]="p">{{ p | label }}</option> }
          </select>
        </label>
      </div>
      <label>Deadline <input type="datetime-local" name="deadline" [(ngModel)]="task.deadline" required /></label>
      <div class="row">
        <label>Latitude (optional)
          <input type="number" name="latitude" [(ngModel)]="task.latitude" min="-90" max="90" step="any" />
        </label>
        <label>Longitude (optional)
          <input type="number" name="longitude" [(ngModel)]="task.longitude" min="-180" max="180" step="any" />
        </label>
      </div>
      <button type="submit" [disabled]="form.invalid || busy()">Create the task</button>
      @if (error()) { <p role="alert">{{ error() }}</p> }
    </form>
  `,
})
export class NewTaskComponent extends Screen {
  private readonly router = inject(Router);
  private readonly given = inject(ActivatedRoute).snapshot.queryParamMap;
  readonly types = OPERATION_TYPES;
  readonly priorities = PRIORITIES;
  task = {
    title: this.given.get('title') ?? '', description: this.given.get('title') ?? '',
    operationType: 'WASTE_COLLECTION', priority: 'MEDIUM', deadline: '',
    latitude: this.number('latitude'), longitude: this.number('longitude'),
  };

  save(): Promise<void> {
    return this.run(async () => {
      const { id } = await this.api.post<TaskDetail>('/tasks', this.task);
      await this.router.navigate(['/operations', id]);
    });
  }

  private number(name: string): number | null {
    const value = this.given.get(name);
    return value === null || isNaN(Number(value)) ? null : Number(value);
  }
}
