import { Component, OnInit, input, output, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { errorText } from '../../core/api/api.service';
import { OPERATION_TYPES, StockItem, TaskDetail } from '../../core/api/models';
import { LabelPipe } from '../../shared/label.pipe';
import { Screen } from '../../shared/screen';

/** For the assigned employee: what was done, and the material taken from the city's stock. */
@Component({
  selector: 'app-record-work',
  standalone: true,
  imports: [FormsModule, LabelPipe],
  template: `
    @if (error()) { <p role="alert">{{ error() }}</p> }
    <div class="columns">
      <form class="card" #take="ngForm" (ngSubmit)="takeMaterial()">
        <h2>Take material</h2>
        @if (stockError()) {
          <p role="status">{{ stockError() }}</p>
          <button type="button" class="secondary" (click)="loadStock()">Try again</button>
        } @else {
          <label>Material
            <select name="item" [(ngModel)]="itemId" required>
              <option [ngValue]="null" disabled>Choose…</option>
              @for (s of stock(); track s.id) {
                <option [ngValue]="s.id" [disabled]="s.quantityAvailable === 0">{{ s.name }}, {{ s.quantityAvailable }} {{ s.unit }} left</option>
              }
            </select>
          </label>
          <label>Quantity <input type="number" name="quantity" [(ngModel)]="quantity" required min="1" /></label>
          <button type="submit" [disabled]="take.invalid || busy()">Take from the stock</button>
        }
        @if (taken()) { <p role="status">{{ taken() }}</p> }
      </form>
      <form class="card" #work="ngForm" (ngSubmit)="record()">
        <h2>Record the work done</h2>
        <label>Kind of work
          <select name="type" [(ngModel)]="done.operationType">
            @for (t of types; track t) { <option [value]="t">{{ t | label }}</option> }
          </select>
        </label>
        <div class="row">
          <label>Quantity <input type="number" name="amount" [(ngModel)]="done.quantity" required min="0.01" step="any" /></label>
          <label>Unit
            <input name="unit" [(ngModel)]="done.unit" required maxlength="20" list="units" />
            <datalist id="units"><option value="kg"></option><option value="trees"></option><option value="m²"></option><option value="hours"></option></datalist>
          </label>
        </div>
        <small>Waste given in kg is added to the city's indicators.</small>
        <label>Material used <input name="materials" [(ngModel)]="done.materialsUsed" maxlength="300" /></label>
        <label>Notes <textarea name="notes" [(ngModel)]="done.notes" maxlength="1000" rows="2"></textarea></label>
        <button type="submit" [disabled]="work.invalid || busy()">Record</button>
      </form>
    </div>
  `,
})
export class RecordWorkComponent extends Screen implements OnInit {
  readonly task = input.required<TaskDetail>();
  readonly saved = output<TaskDetail>();
  readonly types = OPERATION_TYPES;
  readonly stock = signal<StockItem[]>([]);
  readonly stockError = signal('');
  readonly taken = signal('');
  itemId: number | null = null;
  quantity: number | null = null;
  done = emptyWork('');

  ngOnInit(): void {
    this.done = emptyWork(this.task().operationType);
    void this.loadStock();
  }

  async loadStock(): Promise<void> {
    try {
      this.stock.set(await this.api.get('/stock', { taskId: this.task().id }));
      this.stockError.set('');
    } catch (error) {
      this.stockError.set(errorText(error));
    }
  }

  takeMaterial(): Promise<void> {
    return this.run(async () => {
      this.taken.set('');
      const item = await this.api.post<StockItem>(`/stock/${this.itemId}/movements`, {
        movementType: 'OUT', quantity: this.quantity, taskId: this.task().id,
      });
      const what = `${item.name}: ${this.quantity} ${item.unit}`;
      this.taken.set(`Taken. ${what}`);
      this.done.materialsUsed = [this.done.materialsUsed, what].filter(Boolean).join(', ').slice(0, 300);
      this.stock.update((all) => all.map((s) => (s.id === item.id ? item : s)));
      this.itemId = null;
      this.quantity = null;
    });
  }

  record(): Promise<void> {
    return this.run(async () => {
      const task = await this.api.post<TaskDetail>(`/tasks/${this.task().id}/operations`, this.done);
      this.done = emptyWork(this.task().operationType);
      this.taken.set('');
      this.saved.emit(task);
    });
  }
}

function emptyWork(operationType: string) {
  return {
    operationType, quantity: null as number | null, unit: operationType === 'WASTE_COLLECTION' ? 'kg' : '',
    materialsUsed: '', notes: '',
  };
}
