import { Component } from '@angular/core';
import { RouterOutlet, RouterLink } from '@angular/router';

@Component({
  selector: 'app-root',
  standalone: true,
  imports: [RouterOutlet, RouterLink],
  template: `
    <header style="background:#0f766e;color:#fff;padding:14px 24px;display:flex;gap:20px;align-items:center;">
      <strong>GreenCity Portal</strong>
      <nav style="display:flex;gap:14px;font-size:14px;">
        <a routerLink="/complaints" style="color:#ccfbf1;">Complaints (MS1)</a>
        <a routerLink="/hr" style="color:#ccfbf1;">HR (MS2)</a>
        <a routerLink="/operations" style="color:#ccfbf1;">Field Ops (MS3)</a>
        <a routerLink="/resources" style="color:#ccfbf1;">Resources (MS4)</a>
        <a routerLink="/recommendations" style="color:#ccfbf1;">AI Dispatch (MS5)</a>
      </nav>
    </header>
    <main style="padding:24px;"><router-outlet /></main>
  `,
})
export class AppComponent {}
