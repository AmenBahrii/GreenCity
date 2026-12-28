import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { environment } from '../../../environments/environment';

/** Calls the gateway. Paths start after /api/v1. */
@Injectable({ providedIn: 'root' })
export class ApiService {
  private readonly http = inject(HttpClient);

  get<T>(path: string, params: Record<string, string | number> = {}): Promise<T> {
    return firstValueFrom(this.http.get<T>(this.url(path), { params }));
  }

  post<T>(path: string, body: unknown): Promise<T> {
    return firstValueFrom(this.http.post<T>(this.url(path), body));
  }

  put<T>(path: string, body: unknown): Promise<T> {
    return firstValueFrom(this.http.put<T>(this.url(path), body));
  }

  patch<T>(path: string, body: unknown): Promise<T> {
    return firstValueFrom(this.http.patch<T>(this.url(path), body));
  }

  delete(path: string): Promise<unknown> {
    return firstValueFrom(this.http.delete(this.url(path)));
  }

  upload<T>(path: string, file: File, fields: Record<string, string> = {}): Promise<T> {
    const form = new FormData();
    form.append('file', file);
    Object.entries(fields).forEach(([name, value]) => form.append(name, value));
    return this.post<T>(path, form);
  }

  /** fileUrl is the full link stored by the service, for example /api/v1/tasks/1/files/a.jpg. */
  file(fileUrl: string): Promise<Blob> {
    return firstValueFrom(this.http.get(fileUrl, { responseType: 'blob' }));
  }

  private url(path: string): string {
    return environment.apiBaseUrl + path;
  }
}

/** The reason given by the service, or a general sentence when none answered. */
export function errorText(error: unknown): string {
  if (!(error instanceof HttpErrorResponse)) {
    throw error;
  }
  const fields = Object.values((error.error?.fieldErrors ?? {}) as Record<string, string>);
  if (fields.length) {
    return fields.join('. ');
  }
  const reason = error.error?.message ?? error.error?.detail;
  return typeof reason === 'string' && reason ? reason : 'The service is not answering. Try again in a moment.';
}

export function isNotFound(error: unknown): boolean {
  return error instanceof HttpErrorResponse && error.status === 404;
}
