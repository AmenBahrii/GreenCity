import { Routes } from '@angular/router';
import { requireRole } from './core/auth/auth.guard';
import { Role } from './core/auth/auth.service';
import { HomeComponent } from './features/home/home.component';

/** The menu. Areas with several pages have their routes below, the others are opened by "load". */
export const areas: { path: string; label: string; roles: Role[]; load?: () => Promise<any> }[] = [
  {
    path: 'complaints', label: 'Complaints', roles: ['CITIZEN', 'ADMIN'],
    load: () => import('./features/complaints/complaints.component').then((m) => m.ComplaintsComponent),
  },
  {
    path: 'operations', label: 'Field operations', roles: ['EMPLOYEE', 'ADMIN'],
    load: () => import('./features/operations/operations.component').then((m) => m.OperationsComponent),
  },
  { path: 'hr', label: 'Human resources', roles: ['EMPLOYEE', 'ADMIN'] },
  { path: 'resources', label: 'Resources', roles: ['ADMIN'] },
  {
    path: 'recommendations', label: 'AI recommendations', roles: ['ADMIN'],
    load: () => import('./features/recommendations/recommendations.component').then((m) => m.RecommendationsComponent),
  },
  {
    path: 'city', label: 'City', roles: ['ADMIN'],
    load: () => import('./features/city/city.component').then((m) => m.CityComponent),
  },
];

export const routes: Routes = [
  { path: '', component: HomeComponent, pathMatch: 'full' },
  {
    path: 'complaints/new', canActivate: [requireRole('CITIZEN')],
    loadComponent: () => import('./features/complaints/new-complaint.component').then((m) => m.NewComplaintComponent),
  },
  {
    path: 'complaints/:id/edit', canActivate: [requireRole('CITIZEN')],
    loadComponent: () => import('./features/complaints/new-complaint.component').then((m) => m.NewComplaintComponent),
  },
  {
    path: 'complaints/:id', canActivate: [requireRole('CITIZEN', 'ADMIN')],
    loadComponent: () => import('./features/complaints/complaint-detail.component').then((m) => m.ComplaintDetailComponent),
  },
  {
    path: 'operations/new', canActivate: [requireRole('ADMIN')],
    loadComponent: () => import('./features/operations/new-task.component').then((m) => m.NewTaskComponent),
  },
  {
    path: 'operations/:id', canActivate: [requireRole('EMPLOYEE', 'ADMIN')],
    loadComponent: () => import('./features/operations/task-detail.component').then((m) => m.TaskDetailComponent),
  },
  {
    path: 'hr', canActivate: [requireRole('EMPLOYEE', 'ADMIN')],
    children: [
      { path: '', loadComponent: () => import('./features/hr/hr.component').then((m) => m.HrComponent) },
      { path: 'attendance', loadComponent: () => import('./features/hr/attendance.component').then((m) => m.AttendanceComponent) },
      { path: 'leave', loadComponent: () => import('./features/hr/leave.component').then((m) => m.LeaveComponent) },
      { path: 'overtime', loadComponent: () => import('./features/hr/overtime.component').then((m) => m.OvertimeComponent) },
    ],
  },
  {
    path: 'resources', canActivate: [requireRole('ADMIN')],
    children: [
      { path: '', loadComponent: () => import('./features/resources/resources.component').then((m) => m.ResourcesComponent) },
      { path: 'bins', loadComponent: () => import('./features/resources/bins.component').then((m) => m.BinsComponent) },
      { path: 'stock', loadComponent: () => import('./features/resources/stock.component').then((m) => m.StockComponent) },
      {
        path: 'maintenance',
        loadComponent: () => import('./features/resources/maintenance.component').then((m) => m.MaintenanceComponent),
      },
      {
        path: 'indicators',
        loadComponent: () => import('./features/resources/indicators.component').then((m) => m.IndicatorsComponent),
      },
    ],
  },
  ...areas.filter((area) => area.load)
    .map(({ path, roles, load }) => ({ path, canActivate: [requireRole(...roles)], loadComponent: load })),
  { path: '**', redirectTo: '' },
];
