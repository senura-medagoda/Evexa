import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { Role } from '../../core/models/api.models';
import { AuthService } from '../../core/services/auth.service';
import { toApiError } from '../../core/util/api-error';
import { homeFor } from '../../core/util/role-home';
import { LOGIN_PORTALS, LoginPortal, PortalConfig } from './portals';

@Component({
  selector: 'app-login',
  imports: [ReactiveFormsModule, RouterLink],
  templateUrl: './login.component.html',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class LoginComponent {
  private readonly fb = inject(NonNullableFormBuilder);
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  private readonly route = inject(ActivatedRoute);

  /** Which login form this is: set by the route's `data: { portal: ... }`. */
  protected readonly portal: PortalConfig =
    LOGIN_PORTALS[(this.route.snapshot.data['portal'] as LoginPortal | undefined) ?? 'CUSTOMER'];

  protected readonly form = this.fb.group({
    email: ['', [Validators.required, Validators.email]],
    password: ['', [Validators.required]],
  });

  protected readonly submitting = signal(false);
  protected readonly errorMessage = signal<string | null>(null);
  protected readonly notice = signal<string | null>(this.noticeFromQuery());

  protected submit(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    this.submitting.set(true);
    this.errorMessage.set(null);

    this.auth.login(this.form.getRawValue()).subscribe({
      next: (response) => {
        if (!this.portal.allowedRoles.includes(response.user.role)) {
          // Right password, wrong door: drop the session we just created and explain.
          this.auth.logout(false);
          this.errorMessage.set(`This account cannot log in here. ${this.portal.wrongPortalHint}`);
          this.submitting.set(false);
          return;
        }
        void this.router.navigateByUrl(this.safeReturnUrl(response.user.role));
      },
      error: (error: unknown) => {
        this.errorMessage.set(toApiError(error).message);
        this.submitting.set(false);
      },
    });
  }

  /** Only follow return URLs that stay inside our own app (blocks "open redirect" tricks). */
  private safeReturnUrl(role: Role): string {
    const returnUrl = this.route.snapshot.queryParamMap.get('returnUrl');
    return returnUrl !== null && returnUrl.startsWith('/') && !returnUrl.startsWith('//')
      ? returnUrl
      : homeFor(role);
  }

  private noticeFromQuery(): string | null {
    const registered = this.route.snapshot.queryParamMap.get('registered');
    if (registered === 'ORGANIZER') {
      return 'Account created. An administrator must approve your organizer account before you can log in.';
    }
    return registered !== null ? 'Account created. You can log in now.' : null;
  }
}
