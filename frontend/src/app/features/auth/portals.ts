import { AccountType, Role } from '../../core/models/api.models';

export type LoginPortal = 'CUSTOMER' | 'ORGANIZER' | 'ADMIN';

export interface PortalConfig {
  heading: string;
  intro: string;
  /** Roles that may sign in through this form. */
  allowedRoles: readonly Role[];
  /** Where to send people who used the wrong form. */
  wrongPortalHint: string;
  registerLink: string | null;
  registerText: string;
}

export const LOGIN_PORTALS: Record<LoginPortal, PortalConfig> = {
  CUSTOMER: {
    heading: 'Log in',
    intro: 'Welcome back. Log in to book tickets.',
    allowedRoles: ['CUSTOMER'],
    wrongPortalHint: 'Organizers and staff log in at /organizer/login, administrators at /admin/login.',
    registerLink: '/register',
    registerText: 'Create an account',
  },
  ORGANIZER: {
    heading: 'Organizer login',
    intro: 'For event organizers and door staff.',
    allowedRoles: ['ORGANIZER', 'STAFF'],
    wrongPortalHint: 'Customers log in at /login, administrators at /admin/login.',
    registerLink: '/organizer/register',
    registerText: 'Register as an organizer',
  },
  ADMIN: {
    heading: 'Administrator login',
    intro: 'Restricted area.',
    allowedRoles: ['ADMIN'],
    wrongPortalHint: 'Customers log in at /login, organizers at /organizer/login.',
    registerLink: null,
    registerText: '',
  },
};

export interface RegisterPortalConfig {
  accountType: AccountType;
  heading: string;
  intro: string;
  loginLink: string;
  loginText: string;
}

export const REGISTER_PORTALS: Record<AccountType, RegisterPortalConfig> = {
  CUSTOMER: {
    accountType: 'CUSTOMER',
    heading: 'Create your account',
    intro: 'Book tickets for events near you.',
    loginLink: '/login',
    loginText: 'Log in',
  },
  ORGANIZER: {
    accountType: 'ORGANIZER',
    heading: 'Become an organizer',
    intro: 'List events and sell tickets. An administrator must approve your account before you can log in.',
    loginLink: '/organizer/login',
    loginText: 'Organizer login',
  },
};
