import { Routes } from '@angular/router';
import { authGuard, guestGuard, roleGuard } from './core/guards/auth.guard';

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
    path: 'checkout/:id',
    title: 'Checkout | Evexa',
    canActivate: [roleGuard('CUSTOMER')],
    loadComponent: () =>
      import('./features/booking/checkout.component').then((m) => m.CheckoutComponent),
  },
  {
    path: 'payment/return',
    title: 'Payment | Evexa',
    canActivate: [roleGuard('CUSTOMER')],
    data: { outcome: 'return' },
    loadComponent: () =>
      import('./features/booking/payment-return.component').then((m) => m.PaymentReturnComponent),
  },
  {
    path: 'payment/cancelled',
    title: 'Payment cancelled | Evexa',
    canActivate: [roleGuard('CUSTOMER')],
    data: { outcome: 'cancelled' },
    loadComponent: () =>
      import('./features/booking/payment-return.component').then((m) => m.PaymentReturnComponent),
  },
  {
    path: 'bookings',
    title: 'My bookings | Evexa',
    canActivate: [roleGuard('CUSTOMER')],
    loadComponent: () =>
      import('./features/booking/my-bookings.component').then((m) => m.MyBookingsComponent),
  },
  {
    path: 'bookings/:id',
    title: 'Booking | Evexa',
    canActivate: [roleGuard('CUSTOMER')],
    loadComponent: () =>
      import('./features/booking/booking-detail.component').then((m) => m.BookingDetailComponent),
  },
  {
    path: 'login',
    canActivate: [guestGuard],
    title: 'Log in | Evexa',
    data: { portal: 'CUSTOMER' },
    loadComponent: () => import('./features/auth/login.component').then((m) => m.LoginComponent),
  },
  {
    path: 'register',
    canActivate: [guestGuard],
    title: 'Sign up | Evexa',
    data: { accountType: 'CUSTOMER' },
    loadComponent: () =>
      import('./features/auth/register.component').then((m) => m.RegisterComponent),
  },
  {
    path: 'organizer/login',
    canActivate: [guestGuard],
    title: 'Organizer login | Evexa',
    data: { portal: 'ORGANIZER' },
    loadComponent: () => import('./features/auth/login.component').then((m) => m.LoginComponent),
  },
  {
    path: 'organizer/register',
    canActivate: [guestGuard],
    title: 'Become an organizer | Evexa',
    data: { accountType: 'ORGANIZER' },
    loadComponent: () =>
      import('./features/auth/register.component').then((m) => m.RegisterComponent),
  },
  {
    path: 'admin/login',
    canActivate: [guestGuard],
    title: 'Administrator login | Evexa',
    data: { portal: 'ADMIN' },
    loadComponent: () => import('./features/auth/login.component').then((m) => m.LoginComponent),
  },
  {
    path: 'organizer',
    title: 'Organizer dashboard | Evexa',
    canActivate: [roleGuard('ORGANIZER')],
    data: {
      heading: 'Organizer dashboard',
      description: 'Your events, image uploads and sales will appear here. Coming in a later part.',
    },
    loadComponent: () =>
      import('./features/dashboard/dashboard.component').then((m) => m.DashboardComponent),
  },
  {
    path: 'staff',
    title: 'Staff | Evexa',
    canActivate: [roleGuard('STAFF')],
    data: { heading: 'Door staff', description: 'The ticket scanner will appear here. Coming in a later part.' },
    loadComponent: () =>
      import('./features/dashboard/dashboard.component').then((m) => m.DashboardComponent),
  },
  {
    path: 'admin',
    title: 'Admin dashboard | Evexa',
    canActivate: [roleGuard('ADMIN')],
    data: {
      heading: 'Admin dashboard',
      description: 'User management and organizer approvals will appear here. Coming in a later part.',
    },
    loadComponent: () =>
      import('./features/dashboard/dashboard.component').then((m) => m.DashboardComponent),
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
