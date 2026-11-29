import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { AccountType } from '../../core/models/api.models';
import { AuthService } from '../../core/services/auth.service';
import { toApiError } from '../../core/util/api-error';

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
    accountType: ['CUSTOMER' as AccountType, [Validators.required]],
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

    const request = this.form.getRawValue();
    this.auth.register(request).subscribe({
      next: () => {
        void this.router.navigate(['/login'], { queryParams: { registered: request.accountType } });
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
