import { HttpClient } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { Router } from '@angular/router';
import { Observable, tap } from 'rxjs';
import { AuthResponse, LoginRequest, RegisterRequest, Role, User } from '../models/api.models';

const STORAGE_KEY = 'evexa.session';

interface StoredSession {
  token: string;
  expiresAt: number; // epoch milliseconds
  user: User;
}

/**
 * Holds the logged-in user and token. Components read the signals; nothing else touches the token.
 */
@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly http = inject(HttpClient);
  private readonly router = inject(Router);

  private readonly session = signal<StoredSession | null>(this.readStoredSession());

  readonly user = computed(() => this.session()?.user ?? null);
  readonly token = computed(() => this.session()?.token ?? null);
  readonly isLoggedIn = computed(() => this.session() !== null);

  login(request: LoginRequest): Observable<AuthResponse> {
    return this.http
      .post<AuthResponse>('/api/v1/auth/login', request)
      .pipe(tap((response) => this.startSession(response)));
  }

  register(request: RegisterRequest): Observable<User> {
    return this.http.post<User>('/api/v1/auth/register', request);
  }

  logout(redirectToLogin = true): void {
    this.session.set(null);
    this.removeStoredSession();
    if (redirectToLogin) {
      void this.router.navigate(['/login']);
    }
  }

  hasRole(...roles: Role[]): boolean {
    const user = this.user();
    return user !== null && roles.includes(user.role);
  }

  /** Asks the server who we are now, so a role change or a block is noticed after a page reload. */
  refreshUser(): void {
    if (!this.isLoggedIn()) {
      return;
    }
    this.http.get<User>('/api/v1/users/me').subscribe({
      next: (user) => this.replaceUser(user),
      error: () => {
        // A 401 is handled by the interceptor (it logs us out); other errors can be ignored here.
      },
    });
  }

  private startSession(response: AuthResponse): void {
    const session: StoredSession = {
      token: response.accessToken,
      expiresAt: Date.now() + response.expiresInSeconds * 1000,
      user: response.user,
    };
    this.session.set(session);
    this.writeStoredSession(session);
  }

  private replaceUser(user: User): void {
    const current = this.session();
    if (current === null) {
      return;
    }
    const updated = { ...current, user };
    this.session.set(updated);
    this.writeStoredSession(updated);
  }

  private readStoredSession(): StoredSession | null {
    try {
      const raw = localStorage.getItem(STORAGE_KEY);
      if (raw === null) {
        return null;
      }
      const stored = JSON.parse(raw) as StoredSession;
      if (!stored.token || stored.expiresAt <= Date.now()) {
        localStorage.removeItem(STORAGE_KEY);
        return null;
      }
      return stored;
    } catch {
      return null; // storage blocked or corrupted JSON: behave as logged out
    }
  }

  private writeStoredSession(session: StoredSession): void {
    try {
      localStorage.setItem(STORAGE_KEY, JSON.stringify(session));
    } catch {
      // Storage may be unavailable (private mode); the session then lives only until the page reloads.
    }
  }

  private removeStoredSession(): void {
    try {
      localStorage.removeItem(STORAGE_KEY);
    } catch {
      // nothing to do
    }
  }
}
