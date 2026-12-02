import { Role } from '../models/api.models';

/** The page each kind of user lands on after logging in (or when they open a page that is not for them). */
export function homeFor(role: Role): string {
  switch (role) {
    case 'ADMIN':
      return '/admin';
    case 'ORGANIZER':
      return '/organizer';
    case 'STAFF':
      return '/staff';
    case 'CUSTOMER':
      return '/events'; // becomes "My tickets" when that page exists
  }
}
