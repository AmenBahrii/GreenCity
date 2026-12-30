import { Component, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { Bin } from '../../core/api/models';
import { BadgeComponent } from '../../shared/badge.component';
import { LabelPipe } from '../../shared/label.pipe';
import { Screen } from '../../shared/screen';
import { TabsComponent } from '../../shared/tabs.component';

@Component({
  selector: 'app-bins',
  standalone: true,
  imports: [FormsModule, RouterLink, BadgeComponent, LabelPipe, TabsComponent],
  template: `
    <app-tabs area="resources" />
    <h1>Bins</h1>
    <p>The fullest first. From {{ full }}% on, plan a collection.</p>
    @if (error()) { <p role="alert">{{ error() }}</p> }
    <div class="table"><table>
      <thead><tr><th>Bin</th><th>Condition</th><th>Filled</th><th>Capacity</th><th>Actions</th></tr></thead>
      <tbody>
        @for (b of bins(); track b.id) {
          <tr>
            <td class="nowrap"><a [href]="'https://www.openstreetmap.org/?mlat=' + b.latitude + '&mlon=' + b.longitude + '#map=17/' + b.latitude + '/' + b.longitude"
              target="_blank" rel="noopener noreferrer" [attr.aria-label]="b.reference + ' on a map'">{{ b.reference }}</a></td>
            <td><app-badge [value]="b.condition" /></td>
            <td>
              <label class="meter"><meter min="0" max="100" [high]="full - 0.1" optimum="0" [value]="b.fillLevel"></meter> {{ b.fillLevel }}%</label>
            </td>
            <td>{{ b.capacity }} litres</td>
            <td>
              <div class="buttons">
                <button type="button" class="secondary" (click)="edit(b)">Update</button>
                @if (b.fillLevel >= full) {
                  <a class="button" routerLink="/operations/new"
                    [queryParams]="{ title: 'Empty bin ' + b.reference, latitude: b.latitude, longitude: b.longitude }">Plan collection</a>
                }
              </div>
            </td>
          </tr>
        } @empty { <tr><td colspan="5" class="muted">{{ busy() ? 'Loading…' : error() ? 'Not available.' : 'No bin yet.' }}</td></tr> }
      </tbody>
    </table></div>

    <div class="columns">
      @if (selected(); as b) {
        <form class="card" #report="ngForm" (ngSubmit)="save(b)">
          <h2>Update {{ b.reference }}</h2>
          <label>Filled, in % <input type="number" name="fill" [(ngModel)]="fillLevel" required min="0" max="100" /></label>
          <label>Condition
            <select name="condition" [(ngModel)]="condition">
              @for (c of conditions; track c) { <option [value]="c">{{ c | label }}</option> }
            </select>
          </label>
          <button type="submit" [disabled]="report.invalid || busy()">Save</button>
        </form>
      }
      <form class="card" #form="ngForm" (ngSubmit)="add()">
        <h2>Add a bin</h2>
        <label>Reference <input name="reference" [(ngModel)]="fresh.reference" required maxlength="30" /></label>
        <div class="row">
          <label>Latitude <input type="number" name="latitude" [(ngModel)]="fresh.latitude" required min="-90" max="90" step="any" /></label>
          <label>Longitude <input type="number" name="longitude" [(ngModel)]="fresh.longitude" required min="-180" max="180" step="any" /></label>
        </div>
        <label>Capacity in litres <input type="number" name="capacity" [(ngModel)]="fresh.capacity" required min="1" /></label>
        <button type="submit" [disabled]="form.invalid || busy()">Add</button>
      </form>
    </div>
  `,
})
export class BinsComponent extends Screen {
  readonly full = 80;
  readonly conditions = ['GOOD', 'DAMAGED', 'OUT_OF_SERVICE'];
  readonly bins = signal<Bin[]>([]);
  readonly selected = signal<Bin | null>(null);
  fillLevel = 0;
  condition = 'GOOD';
  fresh = emptyBin();

  constructor() {
    super();
    void this.run(() => this.load());
  }

  edit(bin: Bin): void {
    this.fillLevel = bin.fillLevel;
    this.condition = bin.condition;
    this.selected.set(bin);
  }

  save(bin: Bin): Promise<void> {
    return this.run(async () => {
      await this.api.patch(`/bins/${bin.id}/telemetry`, { fillLevel: this.fillLevel, condition: this.condition });
      this.selected.set(null);
      await this.load();
    });
  }

  add(): Promise<void> {
    return this.run(async () => {
      await this.api.post('/bins', this.fresh);
      this.fresh = emptyBin();
      await this.load();
    });
  }

  private async load(): Promise<void> {
    this.bins.set(await this.api.get('/bins'));
  }
}

function emptyBin() {
  return { reference: '', latitude: null as number | null, longitude: null as number | null, capacity: 1100 };
}
