import { Routes } from '@angular/router';
import { authGuard } from './core/guards/auth.guard';

export const routes: Routes = [
  { path: '', pathMatch: 'full', redirectTo: 'events' },
  {
    path: 'events',
    title: 'Events | Evexa',
    loadComponent: () =>
      import('./features/events/event-list.component').then((m) => m.EventListComponent),
  },
  {
    path: 'events/:id',
    title: 'Event | Evexa',
    loadComponent: () =>
      import('./features/events/event-detail.component').then((m) => m.EventDetailComponent),
  },
  {
    path: 'login',
    title: 'Log in | Evexa',
    loadComponent: () => import('./features/auth/login.component').then((m) => m.LoginComponent),
  },
  {
    path: 'register',
    title: 'Sign up | Evexa',
    loadComponent: () =>
      import('./features/auth/register.component').then((m) => m.RegisterComponent),
  },
  {
    path: 'profile',
    title: 'My profile | Evexa',
    canActivate: [authGuard],
    loadComponent: () =>
      import('./features/account/profile.component').then((m) => m.ProfileComponent),
  },
  {
    path: '**',
    title: 'Not found | Evexa',
    loadComponent: () =>
      import('./shared/not-found.component').then((m) => m.NotFoundComponent),
  },
];
