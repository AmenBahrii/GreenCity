import { DatePipe, KeyValuePipe, PercentPipe } from '@angular/common';
import { Component, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { ModelVersion, PastRecommendation } from '../../core/api/models';
import { BadgeComponent } from '../../shared/badge.component';
import { LabelPipe } from '../../shared/label.pipe';
import { Screen } from '../../shared/screen';

const MEANING: Record<string, string> = {
  specialty: 'The right specialty for the problem, with experience and certification',
  availability: 'How soon the employee has a free working day',
  workload: 'Fewer unfinished tasks give a better score',
  deadline: 'Free before the deadline, with few other urgent tasks',
  overtime: 'Less overtime in the last 30 days gives a better score',
};

@Component({
  selector: 'app-recommendations',
  standalone: true,
  imports: [DatePipe, KeyValuePipe, LabelPipe, PercentPipe, RouterLink, BadgeComponent],
  template: `
    <h1>AI recommendations</h1>
    <p>When you validate a complaint, the three best employees are suggested on its task page.
      You always decide, and choosing somebody else only needs a reason.</p>
    @if (error()) { <p role="alert">{{ error() }}</p> }

    @if (history(); as rows) {
      <h2>Suggestions and choices</h2>
      @if (rows.length) {
        <div class="table"><table>
          <thead><tr><th>Date</th><th>Complaint</th><th>First suggestion</th><th>Your choice</th><th>Result</th></tr></thead>
          <tbody>
            @for (r of rows; track r.recommendationId) {
              <tr>
                <td>{{ r.generatedAt | date: 'd MMM, HH:mm' }}</td>
                <td><a [routerLink]="['/complaints', r.complaintId]">Complaint {{ r.complaintId }}</a></td>
                <td>{{ r.candidates[0]?.employeeName ?? 'Nobody free' }}</td>
                <td>{{ choice(r) }}@if (r.overrideReason) { <small>{{ r.overrideReason }}</small> }</td>
                <td>@if (r.taskOutcome) { <app-badge [value]="r.taskOutcome" /> }</td>
              </tr>
            }
          </tbody>
        </table></div>
      } @else {
        <p class="muted">None yet.</p>
      }
    }

    @for (m of models(); track m.version) {
      <h2>How the score is made</h2>
      <p>{{ m.modelName }}, version {{ m.version }}. {{ m.description }}.
        @if (m.accuracy !== null) { The first suggestion was followed {{ m.accuracy | percent }} of the time. }</p>
      <div class="table"><table>
        <thead><tr><th>Score</th><th>Weight</th><th>Meaning</th></tr></thead>
        <tbody>
          @for (w of m.weights | keyvalue: byWeight; track w.key) {
            <tr><td>{{ w.key | label }}</td><td>{{ w.value | percent }}</td><td>{{ meaning[w.key] }}</td></tr>
          }
        </tbody>
      </table></div>
    }
  `,
})
export class RecommendationsComponent extends Screen {
  readonly models = signal<ModelVersion[]>([]);
  readonly history = signal<PastRecommendation[] | null>(null);
  readonly meaning = MEANING;
  readonly byWeight = (a: { value: number }, b: { value: number }) => b.value - a.value;

  constructor() {
    super();
    void this.run(async () => {
      this.models.set(await this.api.get('/models'));
      this.history.set(await this.api.get('/recommendations'));
    });
  }

  choice(r: PastRecommendation): string {
    if (r.selectedEmployeeId === null) {
      return 'Not assigned yet';
    }
    return r.candidates.find((c) => c.employeeId === r.selectedEmployeeId)?.employeeName ?? 'Somebody else';
  }
}
