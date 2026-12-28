import { Routes } from '@angular/router';
import { requireRole } from './core/auth/auth.guard';
import { Role } from './core/auth/auth.service';
import { HomeComponent } from './features/home/home.component';

/** One list for both the menu and the guards, so a role never sees a link it cannot open. */
export const areas: { path: string; label: string; roles: Role[]; load: () => Promise<any> }[] = [
  {
    path: 'complaints', label: 'Complaints', roles: ['CITIZEN', 'ADMIN'],
    load: () => import('./features/complaints/complaints.component').then((m) => m.ComplaintsComponent),
  },
  {
    path: 'operations', label: 'Field operations', roles: ['EMPLOYEE', 'ADMIN'],
    load: () => import('./features/operations/operations.component').then((m) => m.OperationsComponent),
  },
  {
    path: 'hr', label: 'Human resources', roles: ['EMPLOYEE', 'ADMIN'],
    load: () => import('./features/hr/hr.component').then((m) => m.HrComponent),
  },
  {
    path: 'resources', label: 'Resources', roles: ['EMPLOYEE', 'ADMIN'],
    load: () => import('./features/resources/resources.component').then((m) => m.ResourcesComponent),
  },
  {
    path: 'recommendations', label: 'AI recommendations', roles: ['ADMIN'],
    load: () => import('./features/recommendations/recommendations.component').then((m) => m.RecommendationsComponent),
  },
];

export const routes: Routes = [
  { path: '', component: HomeComponent, pathMatch: 'full' },
  ...areas.map(({ path, roles, load }) => ({ path, canActivate: [requireRole(...roles)], loadComponent: load })),
  { path: '**', redirectTo: '' },
];
