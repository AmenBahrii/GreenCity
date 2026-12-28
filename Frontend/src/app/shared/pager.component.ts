import { Component, input, output } from '@angular/core';
import { Page } from '../core/api/models';

@Component({
  selector: 'app-pager',
  standalone: true,
  template: `
    @if (page().totalPages > 1) {
      <nav class="actions" aria-label="Pages">
        <button type="button" class="secondary" [disabled]="page().number === 0"
          (click)="go.emit(page().number - 1)">Previous</button>
        <span>Page {{ page().number + 1 }} of {{ page().totalPages }}</span>
        <button type="button" class="secondary" [disabled]="page().number + 1 >= page().totalPages"
          (click)="go.emit(page().number + 1)">Next</button>
      </nav>
    }
  `,
})
export class PagerComponent {
  readonly page = input.required<Page<unknown>>();
  readonly go = output<number>();
}
