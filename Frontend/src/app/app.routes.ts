import { Routes } from '@angular/router';

export const routes: Routes = [
  { path: 'complaints', loadComponent: () => import('./features/complaints/complaints.component').then((m) => m.ComplaintsComponent) },
  { path: 'hr', loadComponent: () => import('./features/hr/hr.component').then((m) => m.HrComponent) },
  { path: 'operations', loadComponent: () => import('./features/operations/operations.component').then((m) => m.OperationsComponent) },
  { path: 'resources', loadComponent: () => import('./features/resources/resources.component').then((m) => m.ResourcesComponent) },
  { path: 'recommendations', loadComponent: () => import('./features/recommendations/recommendations.component').then((m) => m.RecommendationsComponent) },
  { path: '', redirectTo: 'complaints', pathMatch: 'full' },
];
