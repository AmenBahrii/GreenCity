import { DatePipe } from '@angular/common';
import { Component, input } from '@angular/core';
import { HistoryEntry } from '../core/api/models';
import { LabelPipe } from './label.pipe';

@Component({
  selector: 'app-history',
  standalone: true,
  imports: [DatePipe, LabelPipe],
  template: `
    <h2>What happened</h2>
    <ol class="history">
      @for (entry of entries(); track $index) {
        <li>
          <strong>{{ entry.newStatus | label }}</strong>
          <time>{{ entry.changedAt | date: 'd MMM y, HH:mm' }}</time>
          @if (entry.comment) { <p>{{ entry.comment }}</p> }
        </li>
      }
    </ol>
  `,
})
export class HistoryComponent {
  readonly entries = input.required<HistoryEntry[]>();
}
