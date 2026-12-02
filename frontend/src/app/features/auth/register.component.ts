import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { AccountType } from '../../core/models/api.models';
import { AuthService } from '../../core/services/auth.service';
import { toApiError } from '../../core/util/api-error';
import { REGISTER_PORTALS, RegisterPortalConfig } from './portals';

@Component({
  selector: 'app-register',
  imports: [ReactiveFormsModule, RouterLink],
  templateUrl: './register.component.html',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class RegisterComponent {
  private readonly fb = inject(NonNullableFormBuilder);
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  private readonly route = inject(ActivatedRoute);

  /** Set by the route's `data: { accountType: ... }`; the account type is never chosen by the visitor. */
  protected readonly portal: RegisterPortalConfig =
    REGISTER_PORTALS[(this.route.snapshot.data['accountType'] as AccountType | undefined) ?? 'CUSTOMER'];

  protected readonly form = this.fb.group({
    fullName: ['', [Validators.required, Validators.maxLength(100)]],
    email: ['', [Validators.required, Validators.email, Validators.maxLength(150)]],
    password: [
      '',
      [
        Validators.required,
        Validators.minLength(8),
        Validators.maxLength(64),
        Validators.pattern(/^(?=.*[A-Za-z])(?=.*\d).+$/), // same rule as the server: a letter and a digit
      ],
    ],
  });

  protected readonly submitting = signal(false);
  protected readonly errorMessage = signal<string | null>(null);
  protected readonly fieldErrors = signal<Record<string, string>>({});

  protected submit(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    this.submitting.set(true);
    this.errorMessage.set(null);
    this.fieldErrors.set({});

    const request = { ...this.form.getRawValue(), accountType: this.portal.accountType };
    this.auth.register(request).subscribe({
      next: () => {
        void this.router.navigate([this.portal.loginLink], {
          queryParams: { registered: request.accountType },
        });
      },
      error: (error: unknown) => {
        const info = toApiError(error);
        this.errorMessage.set(info.message);
        this.fieldErrors.set(info.fieldErrors);
        this.submitting.set(false);
      },
    });
  }
}
