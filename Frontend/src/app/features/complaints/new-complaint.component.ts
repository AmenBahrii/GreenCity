import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router } from '@angular/router';
import { ApiService, errorText } from '../../core/api/api.service';
import { CATEGORIES, ComplaintDetail } from '../../core/api/models';
import { LabelPipe } from '../../shared/label.pipe';

/** Also edits a complaint, as long as nobody has looked at it; its photos are managed on its page. */
@Component({
  selector: 'app-new-complaint',
  standalone: true,
  imports: [FormsModule, LabelPipe],
  template: `
    <h1>{{ id ? 'Edit your complaint' : 'Report a problem' }}</h1>
    <form class="card" #form="ngForm" (ngSubmit)="send()">
      <label>What is it?
        <select name="category" [(ngModel)]="category" required>
          @for (c of categories; track c) { <option [value]="c">{{ c | label }}</option> }
        </select>
      </label>
      <label>Title <input name="title" [(ngModel)]="title" required maxlength="200" /></label>
      <label>Description
        <textarea name="description" [(ngModel)]="description" required maxlength="2000" rows="4"></textarea>
      </label>
      <fieldset>
        <legend>Where is it?</legend>
        <button type="button" class="secondary" (click)="locate()">Use my position</button>
        <div class="row">
          <label>Latitude
            <input type="number" name="latitude" [(ngModel)]="latitude" required min="-90" max="90" step="any" />
          </label>
          <label>Longitude
            <input type="number" name="longitude" [(ngModel)]="longitude" required min="-180" max="180" step="any" />
          </label>
        </div>
      </fieldset>
      @if (!id) {
        <label>Photos (JPEG, PNG or PDF, 5 MB each)
          <input #photos type="file" accept="image/jpeg,image/png,application/pdf" multiple
            (change)="files = photos.files" />
        </label>
      }
      <button type="submit" [disabled]="form.invalid || busy()">{{ busy() ? 'Sending…' : id ? 'Save' : 'Send' }}</button>
      @if (error()) { <p role="alert">{{ error() }}</p> }
    </form>
  `,
})
export class NewComplaintComponent {
  private readonly api = inject(ApiService);
  private readonly router = inject(Router);
  readonly id = inject(ActivatedRoute).snapshot.paramMap.get('id');
  readonly categories = CATEGORIES;
  readonly busy = signal(false);
  readonly error = signal('');

  category = CATEGORIES[0];
  title = '';
  description = '';
  latitude: number | null = null;
  longitude: number | null = null;
  files: FileList | null = null;

  private priority: string | null = null;

  constructor() {
    if (this.id) {
      this.api.get<ComplaintDetail>(`/complaints/${this.id}`).then(
        (c) => {
          ({ category: this.category, title: this.title, description: this.description, latitude: this.latitude,
            longitude: this.longitude, priority: this.priority } = c);
        },
        (error) => this.error.set(errorText(error)),
      );
    }
  }

  locate(): void {
    navigator.geolocation.getCurrentPosition(
      ({ coords }) => {
        this.latitude = Number(coords.latitude.toFixed(6));
        this.longitude = Number(coords.longitude.toFixed(6));
        this.error.set('');
      },
      () => this.error.set('Your position is not available. Type the coordinates instead.'),
    );
  }

  async send(): Promise<void> {
    this.busy.set(true);
    try {
      const complaint = {
        category: this.category, title: this.title, description: this.description,
        latitude: this.latitude, longitude: this.longitude,
      };
      if (this.id) {
        await this.api.put(`/complaints/${this.id}`, { ...complaint, priority: this.priority });
        await this.router.navigate(['/complaints', this.id]);
        return;
      }
      const { id } = await this.api.post<ComplaintDetail>('/complaints', complaint);
      let failed = '';
      for (const file of Array.from(this.files ?? [])) {
        try {
          await this.api.upload(`/complaints/${id}/attachments`, file);
        } catch (error) {
          failed = `${file.name} was not added. ${errorText(error)}`;
        }
      }
      // The complaint exists even if a photo was refused; its page lets the citizen add another one
      await this.router.navigate(['/complaints', id], { state: { message: failed } });
    } catch (error) {
      this.error.set(errorText(error));
      this.busy.set(false);
    }
  }
}
