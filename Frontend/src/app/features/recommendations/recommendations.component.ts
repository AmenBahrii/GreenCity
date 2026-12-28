import { KeyValuePipe, PercentPipe } from '@angular/common';
import { Component, inject, signal } from '@angular/core';
import { ApiService, errorText } from '../../core/api/api.service';
import { ModelVersion } from '../../core/api/models';
import { LabelPipe } from '../../shared/label.pipe';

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
  imports: [KeyValuePipe, LabelPipe, PercentPipe],
  template: `
    <h1>AI recommendations</h1>
    <p>When you validate a complaint, the three best employees are suggested on its task page.
      You always decide, and choosing somebody else only needs a reason.</p>
    @if (error()) { <p role="alert">{{ error() }}</p> }
    @for (m of models(); track m.version) {
      <h2>{{ m.version }}</h2>
      <p>{{ m.description }}.</p>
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
export class RecommendationsComponent {
  readonly models = signal<ModelVersion[]>([]);
  readonly error = signal('');
  readonly meaning = MEANING;
  readonly byWeight = (a: { value: number }, b: { value: number }) => b.value - a.value;

  constructor() {
    inject(ApiService).get<ModelVersion[]>('/models').then(
      (models) => this.models.set(models),
      (error) => this.error.set(errorText(error)),
    );
  }
}
