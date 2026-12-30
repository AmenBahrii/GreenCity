import { DatePipe } from '@angular/common';
import { Component, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { StockItem, StockMovement } from '../../core/api/models';
import { BadgeComponent } from '../../shared/badge.component';
import { Screen } from '../../shared/screen';
import { TabsComponent } from '../../shared/tabs.component';

@Component({
  selector: 'app-stock',
  standalone: true,
  imports: [FormsModule, RouterLink, DatePipe, BadgeComponent, TabsComponent],
  template: `
    <app-tabs area="resources" />
    <h1>Stock</h1>
    <p>Employees take material from here for their tasks. Choose an item to see its movements.</p>
    @if (error()) { <p role="alert">{{ error() }}</p> }
    <div class="table"><table>
      <thead><tr><th>Item</th><th>Level</th><th>Available</th><th>Minimum</th></tr></thead>
      <tbody>
        @for (s of items(); track s.id) {
          <tr>
            <td><button type="button" class="link" (click)="open(s)">{{ s.name }}</button>
              @if (s.description) { <small>{{ s.description }}</small> }</td>
            <td><app-badge [value]="s.low ? 'LOW_STOCK' : 'ENOUGH'" /></td>
            <td>{{ s.quantityAvailable }} {{ s.unit }}</td>
            <td>{{ s.minimumQuantity }}</td>
          </tr>
        } @empty { <tr><td colspan="4" class="muted">{{ busy() ? 'Loading…' : error() ? 'Not available.' : 'Nothing in stock yet.' }}</td></tr> }
      </tbody>
    </table></div>

    <div class="columns">
      @if (selected(); as s) {
        <section class="card">
          <h2>{{ s.name }}</h2>
          <form class="stack" #form="ngForm" (ngSubmit)="move(s)">
            <label class="choice"><input type="radio" name="type" value="IN" [(ngModel)]="movement.movementType" /> Bring in</label>
            <label class="choice"><input type="radio" name="type" value="OUT" [(ngModel)]="movement.movementType" /> Take out</label>
            <label>Quantity, in {{ s.unit }}
              <input type="number" name="quantity" [(ngModel)]="movement.quantity" required min="1" />
            </label>
            <button type="submit" [disabled]="form.invalid || busy()">Save</button>
          </form>
          <h3>Last movements</h3>
          <ul>
            @for (m of movements(); track m.id) {
              <li>{{ m.movementType === 'IN' ? '+' : '−' }}{{ m.quantity }} <time>{{ m.movementDate | date: 'd MMM y, HH:mm' }}</time>
                @if (m.taskId) { for <a [routerLink]="['/operations', m.taskId]">task {{ m.taskId }}</a> }</li>
            } @empty { <li>None yet</li> }
          </ul>
        </section>
      }
      <form class="card" #item="ngForm" (ngSubmit)="add()">
        <h2>Add an item</h2>
        <label>Name <input name="name" [(ngModel)]="fresh.name" required maxlength="80" /></label>
        <label>Description <input name="description" [(ngModel)]="fresh.description" maxlength="300" /></label>
        <label>Unit <input name="unit" [(ngModel)]="fresh.unit" required maxlength="20" placeholder="litres" /></label>
        <div class="row">
          <label>Available now <input type="number" name="available" [(ngModel)]="fresh.quantityAvailable" required min="0" /></label>
          <label>Minimum <input type="number" name="minimum" [(ngModel)]="fresh.minimumQuantity" required min="0" /></label>
        </div>
        <button type="submit" [disabled]="item.invalid || busy()">Add</button>
      </form>
    </div>
  `,
})
export class StockComponent extends Screen {
  readonly items = signal<StockItem[]>([]);
  readonly selected = signal<StockItem | null>(null);
  readonly movements = signal<StockMovement[]>([]);
  movement = { movementType: 'IN', quantity: null as number | null };
  fresh = emptyItem();

  constructor() {
    super();
    void this.run(() => this.load());
  }

  open(item: StockItem): Promise<void> {
    return this.run(() => this.show(item));
  }

  move(item: StockItem): Promise<void> {
    return this.run(async () => {
      const changed = await this.api.post<StockItem>(`/stock/${item.id}/movements`, this.movement);
      this.movement = { movementType: 'IN', quantity: null };
      await this.show(changed);
      await this.load();
    });
  }

  add(): Promise<void> {
    return this.run(async () => {
      await this.api.post('/stock', this.fresh);
      this.fresh = emptyItem();
      await this.load();
    });
  }

  private async show(item: StockItem): Promise<void> {
    this.movements.set(await this.api.get(`/stock/${item.id}/movements`));
    this.selected.set(item);
  }

  private async load(): Promise<void> {
    this.items.set(await this.api.get('/stock'));
  }
}

function emptyItem() {
  return { name: '', description: '', unit: '', quantityAvailable: 0, minimumQuantity: 0 };
}
