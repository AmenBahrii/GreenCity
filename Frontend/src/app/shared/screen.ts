import { inject, signal } from '@angular/core';
import { ApiService, errorText } from '../core/api/api.service';

/** What most pages need: the API, a message when it refuses, and buttons that wait for the answer. */
export abstract class Screen {
  protected readonly api = inject(ApiService);
  readonly error = signal('');
  readonly busy = signal(false);

  protected async run(action: () => Promise<unknown>): Promise<void> {
    this.busy.set(true);
    this.error.set('');
    try {
      await action();
    } catch (error) {
      this.error.set(errorText(error));
    } finally {
      this.busy.set(false);
    }
  }
}

/** The day in local time, as a date field writes it. */
export function today(): string {
  const now = new Date();
  return new Date(now.getTime() - now.getTimezoneOffset() * 60_000).toISOString().slice(0, 10);
}
