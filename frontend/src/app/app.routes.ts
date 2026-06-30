import { Routes } from '@angular/router';
import { AuthGuard } from './core/auth.guard';

export const routes: Routes = [
  { path: 'login', loadComponent: () => import('./pages/login/login.component').then(m => m.LoginComponent) },
  { path: 'register', loadComponent: () => import('./pages/register/register.component').then(m => m.RegisterComponent) },
  { path: '', loadComponent: () => import('./pages/dashboard/dashboard.component').then(m => m.DashboardComponent), canActivate: [AuthGuard] },
  { path: 'focus', loadComponent: () => import('./pages/focus/focus.component').then(m => m.FocusComponent), canActivate: [AuthGuard] },
  { path: 'reflections', loadComponent: () => import('./pages/reflections/reflections.component').then(m => m.ReflectionsComponent), canActivate: [AuthGuard] },
  { path: 'preferences', loadComponent: () => import('./pages/preferences/preferences.component').then(m => m.PreferencesComponent), canActivate: [AuthGuard] },
  { path: 'analytics', loadComponent: () => import('./pages/analytics/analytics.component').then(m => m.AnalyticsComponent), canActivate: [AuthGuard] },
  { path: '**', redirectTo: '' }
];
