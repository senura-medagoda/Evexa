import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { ROLES, Role, UserStatus } from '../../core/models/api.models';
import { AdminUserService } from '../../core/services/admin-user.service';
import { toApiError } from '../../core/util/api-error';

const PASSWORD_RULE = /^(?=.*[A-Za-z])(?=.*\d).+$/; // same rule as the server: a letter and a digit

@Component({
  selector: 'app-user-form',
  imports: [ReactiveFormsModule, RouterLink],
  templateUrl: './user-form.component.html',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class UserFormComponent {
  private readonly users = inject(AdminUserService);
  private readonly router = inject(Router);
  private readonly fb = inject(NonNullableFormBuilder);
  private readonly route = inject(ActivatedRoute);

  /** null when creating a new user. */
  protected readonly userId: number | null =
    this.route.snapshot.paramMap.get('id') === null ? null : Number(this.route.snapshot.paramMap.get('id'));

  protected readonly roles = ROLES;
  protected readonly createStatuses: readonly UserStatus[] = ['ACTIVE', 'PENDING_APPROVAL', 'BLOCKED'];
  protected readonly loading = signal(this.userId !== null);
  protected readonly saving = signal(false);
  protected readonly errorMessage = signal<string | null>(null);
  protected readonly fieldErrors = signal<Record<string, string>>({});

  protected readonly form = this.fb.group({
    fullName: ['', [Validators.required, Validators.maxLength(100)]],
    email: ['', [Validators.required, Validators.email, Validators.maxLength(150)]],
    password: [
      '',
      [
        Validators.minLength(8),
        Validators.maxLength(64),
        Validators.pattern(PASSWORD_RULE),
        ...(this.userId === null ? [Validators.required] : []), // optional when editing
      ],
    ],
    role: ['CUSTOMER' as Role, [Validators.required]],
    status: ['ACTIVE' as UserStatus],
  });

  constructor() {
    if (this.userId === null) {
      return;
    }
    if (!Number.isInteger(this.userId) || this.userId <= 0) {
      this.errorMessage.set('That user link is not valid.');
      this.loading.set(false);
      return;
    }
    this.users.get(this.userId).subscribe({
      next: (user) => {
        this.form.patchValue({ fullName: user.fullName, email: user.email, role: user.role });
        this.loading.set(false);
      },
      error: (error: unknown) => {
        this.errorMessage.set(toApiError(error).message);
        this.loading.set(false);
      },
    });
  }

  protected save(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    const raw = this.form.getRawValue();
    this.saving.set(true);
    this.errorMessage.set(null);
    this.fieldErrors.set({});

    const call =
      this.userId === null
        ? this.users.create({
          fullName: raw.fullName.trim(),
          email: raw.email.trim(),
          password: raw.password,
          role: raw.role,
          status: raw.status,
        })
        : this.users.update(this.userId, {
          fullName: raw.fullName.trim(),
          email: raw.email.trim(),
          role: raw.role,
          ...(raw.password === '' ? {} : { password: raw.password }),
        });

    call.subscribe({
      next: () => {
        void this.router.navigate(['/admin']);
      },
      error: (error: unknown) => {
        const info = toApiError(error);
        this.errorMessage.set(info.message);
        this.fieldErrors.set(info.fieldErrors);
        this.saving.set(false);
      },
    });
  }
}
