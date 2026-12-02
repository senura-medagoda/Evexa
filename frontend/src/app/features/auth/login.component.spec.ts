import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { ActivatedRoute, convertToParamMap, provideRouter } from '@angular/router';
import { beforeEach, describe, expect, it } from 'vitest';
import { AuthService } from '../../core/services/auth.service';
import { LoginComponent } from './login.component';

function response(role: string) {
  return {
    accessToken: 't',
    tokenType: 'Bearer',
    expiresInSeconds: 3600,
    user: { id: 1, email: 'a@b.com', fullName: 'A', role, status: 'ACTIVE', createdAt: '2026-01-01T00:00:00Z' },
  };
}

function setup(portal: string) {
  localStorage.clear();
  TestBed.configureTestingModule({
    providers: [
      provideRouter([
        { path: 'events', children: [] },
        { path: 'admin', children: [] },
      ]),
      provideHttpClient(),
      provideHttpClientTesting(),
      { provide: ActivatedRoute, useValue: { snapshot: { data: { portal }, queryParamMap: convertToParamMap({}) } } },
    ],
  });
  const fixture = TestBed.createComponent(LoginComponent);
  fixture.detectChanges();
  const component = fixture.componentInstance as unknown as {
    form: { setValue(v: { email: string; password: string }): void };
    submit(): void;
    errorMessage(): string | null;
  };
  component.form.setValue({ email: 'a@b.com', password: 'Passw0rd1' });
  return { component, http: TestBed.inject(HttpTestingController), auth: TestBed.inject(AuthService) };
}

describe('LoginComponent portals', () => {
  beforeEach(() => TestBed.resetTestingModule());

  it('rejects an admin who uses the customer form', () => {
    const { component, http, auth } = setup('CUSTOMER');
    component.submit();
    http.expectOne('/api/v1/auth/login').flush(response('ADMIN'));
    expect(auth.isLoggedIn()).toBe(false);
    expect(component.errorMessage()).toContain('cannot log in here');
  });

  it('accepts an admin on the admin form', () => {
    const { component, http, auth } = setup('ADMIN');
    component.submit();
    http.expectOne('/api/v1/auth/login').flush(response('ADMIN'));
    expect(auth.isLoggedIn()).toBe(true);
  });
});
