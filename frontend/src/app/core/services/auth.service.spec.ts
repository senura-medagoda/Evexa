import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import { AuthService } from './auth.service';

const loginResponse = {
  accessToken: 'token-123',
  tokenType: 'Bearer',
  expiresInSeconds: 3600,
  user: {
    id: 1,
    email: 'sam@example.com',
    fullName: 'Sam',
    role: 'CUSTOMER',
    status: 'ACTIVE',
    createdAt: '2026-01-01T00:00:00Z',
  },
};

describe('AuthService', () => {
  let auth: AuthService;
  let http: HttpTestingController;

  beforeEach(() => {
    localStorage.clear();
    TestBed.configureTestingModule({
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    });
    auth = TestBed.inject(AuthService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('starts logged out', () => {
    expect(auth.isLoggedIn()).toBe(false);
    expect(auth.user()).toBeNull();
  });

  it('stores the session after a successful login', () => {
    auth.login({ email: 'sam@example.com', password: 'Passw0rd1' }).subscribe();
    http.expectOne('/api/v1/auth/login').flush(loginResponse);

    expect(auth.isLoggedIn()).toBe(true);
    expect(auth.token()).toBe('token-123');
    expect(auth.hasRole('CUSTOMER')).toBe(true);
    expect(auth.hasRole('ADMIN')).toBe(false);
    expect(localStorage.getItem('evexa.session')).toContain('token-123');
  });

  it('clears the session on logout', () => {
    auth.login({ email: 'sam@example.com', password: 'Passw0rd1' }).subscribe();
    http.expectOne('/api/v1/auth/login').flush(loginResponse);

    auth.logout(false);

    expect(auth.isLoggedIn()).toBe(false);
    expect(localStorage.getItem('evexa.session')).toBeNull();
  });
});
