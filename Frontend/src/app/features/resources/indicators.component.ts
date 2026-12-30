import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, signal } from '@angular/core';
import { Indicator } from '../../core/api/models';
import { Screen } from '../../shared/screen';
import { TabsComponent } from '../../shared/tabs.component';

const NAMES = [
  ['TASKS_COMPLETED', 'Tasks finished'],
  ['TASKS_ON_TIME', 'Finished on time'],
  ['WASTE_COLLECTED', 'Waste collected'],
  ['AVERAGE_BIN_FILL', 'Average bin level'],
];

interface Month {
  period: string;
  updated: string;
  values: Record<string, Indicator | undefined>;
}

/** One row per month: services send single figures. */
@Component({
  selector: 'app-indicators',
  standalone: true,
  imports: [DatePipe, DecimalPipe, TabsComponent],
  template: `
    <app-tabs area="resources" />
    <h1>Environmental indicators</h1>
    <p>Counted from finished tasks, the waste employees recorded in kilograms, and the level of the bins.</p>
    @if (error()) { <p role="alert">{{ error() }}</p> }
    @if (months(); as rows) {
      @if (rows.length) {
        <div class="table"><table>
          <thead><tr><th>Month</th>@for (n of names; track n[0]) { <th>{{ n[1] }}</th> }<th>Updated</th></tr></thead>
          <tbody>
            @for (m of rows; track m.period) {
              <tr>
                <td class="nowrap">{{ m.period + '-01' | date: 'MMMM y' }}</td>
                @for (n of names; track n[0]) {
                  <td>@if (m.values[n[0]]; as v) { {{ v.value | number: '1.0-1' }}{{ v.unit === 'tasks' ? '' : ' ' + v.unit }} } @else { – }</td>
                }
                <td>{{ m.updated | date: 'd MMM, HH:mm' }}</td>
              </tr>
            }
          </tbody>
        </table></div>
      } @else {
        <p class="muted">Nothing counted yet. The first finished task or bin update fills this page.</p>
      }
    }
  `,
})
export class IndicatorsComponent extends Screen {
  readonly names = NAMES;
  readonly months = signal<Month[] | null>(null);

  constructor() {
    super();
    void this.run(async () => this.months.set(byMonth(await this.api.get('/indicators'))));
  }
}

function byMonth(indicators: Indicator[]): Month[] {
  const months = new Map<string, Month>();
  for (const i of indicators) {
    const month = months.get(i.period) ?? { period: i.period, updated: '', values: {} };
    month.values[i.indicatorType] = i;
    month.updated = i.calculationDate > month.updated ? i.calculationDate : month.updated;
    months.set(i.period, month);
  }
  return [...months.values()];
}
