import { Component, OnDestroy, effect, inject, input, signal, untracked } from '@angular/core';
import { ApiService } from '../core/api/api.service';

/** An uploaded photo or PDF. It is fetched with the access token, which a plain image address cannot carry. */
@Component({
  selector: 'app-file',
  standalone: true,
  template: `
    @if (failed()) {
      <span class="muted">File not available</span>
    } @else if (source()) {
      <a [href]="source()" target="_blank" rel="noopener">
        @if (isPdf()) { Open the PDF } @else { <img [src]="source()" [alt]="label()" /> }
      </a>
    }
  `,
})
export class FileComponent implements OnDestroy {
  private readonly api = inject(ApiService);
  readonly fileUrl = input.required<string>();
  readonly label = input('Uploaded photo');
  readonly source = signal<string | null>(null);
  readonly failed = signal(false);
  readonly isPdf = () => this.fileUrl().endsWith('.pdf');

  constructor() {
    effect(() => {
      const fileUrl = this.fileUrl();
      // Only a new link reloads the file, not the change of "source" that loading it causes
      untracked(() => void this.load(fileUrl));
    });
  }

  ngOnDestroy(): void {
    this.release();
  }

  private async load(fileUrl: string): Promise<void> {
    this.release();
    try {
      this.source.set(URL.createObjectURL(await this.api.file(fileUrl)));
    } catch {
      this.failed.set(true);
    }
  }

  private release(): void {
    const old = this.source();
    if (old) {
      URL.revokeObjectURL(old);
    }
  }
}
