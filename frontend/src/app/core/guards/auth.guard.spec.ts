import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { ActivatedRouteSnapshot, provideRouter, Router, RouterStateSnapshot, UrlTree } from '@angular/router';
import { beforeEach, describe, expect, it } from 'vitest';
import { AuthService } from '../services/auth.service';
import { guestGuard, roleGuard } from './auth.guard';

function storeSession(role: string): void {
  localStorage.setItem(
    'evexa.session',
    JSON.stringify({
      token: 't',
      expiresAt: Date.now() + 60_000,
      user: { id: 1, email: 'a@b.com', fullName: 'A', role, status: 'ACTIVE', createdAt: '2026-01-01T00:00:00Z' },
    }),
  );
}

function run(guard: typeof guestGuard) {
  return TestBed.runInInjectionContext(() =>
    guard({} as ActivatedRouteSnapshot, { url: '/x' } as RouterStateSnapshot),
  );
}

describe('guards', () => {
  beforeEach(() => {
    localStorage.clear();
    TestBed.resetTestingModule();
    TestBed.configureTestingModule({
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    });
  });

  it('guestGuard lets visitors see the login page', () => {
    expect(run(guestGuard)).toBe(true);
  });

  it('guestGuard sends a logged-in admin to /admin', () => {
    storeSession('ADMIN');
    const result = run(guestGuard) as UrlTree;
    expect(TestBed.inject(Router).serializeUrl(result)).toBe('/admin');
  });

  it('guestGuard sends a logged-in organizer to /organizer', () => {
    storeSession('ORGANIZER');
    const result = run(guestGuard) as UrlTree;
    expect(TestBed.inject(Router).serializeUrl(result)).toBe('/organizer');
  });

  it('roleGuard sends a customer away from the admin page', () => {
    storeSession('CUSTOMER');
    TestBed.inject(AuthService);
    const result = run(roleGuard('ADMIN')) as UrlTree;
    expect(TestBed.inject(Router).serializeUrl(result)).toBe('/events');
  });
});
