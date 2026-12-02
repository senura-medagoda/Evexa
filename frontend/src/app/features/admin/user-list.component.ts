import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { Observable } from 'rxjs';
import { ROLES, Role, USER_STATUSES, User, UserStatus, PageResponse } from '../../core/models/api.models';
import { AdminUserService } from '../../core/services/admin-user.service';
import { AuthService } from '../../core/services/auth.service';
import { toApiError } from '../../core/util/api-error';
import { StatusBadgeComponent } from '../../shared/status-badge.component';

const PAGE_SIZE = 20;

@Component({
  selector: 'app-user-list',
  imports: [ReactiveFormsModule, RouterLink, DatePipe, StatusBadgeComponent],
  templateUrl: './user-list.component.html',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class UserListComponent {
  private readonly users = inject(AdminUserService);
  private readonly fb = inject(NonNullableFormBuilder);
  protected readonly auth = inject(AuthService);

  protected readonly roles = ROLES;
  protected readonly statuses = USER_STATUSES;
  protected readonly filters = this.fb.group({ q: [''], status: [''], role: [''] });

  protected readonly result = signal<PageResponse<User> | null>(null);
  protected readonly loading = signal(false);
  protected readonly errorMessage = signal<string | null>(null);
  protected readonly notice = signal<string | null>(null);
  protected readonly busyId = signal<number | null>(null);
  protected readonly confirmDeleteId = signal<number | null>(null);
  private readonly currentPage = signal(0);

  protected readonly hasPrevious = computed(() => (this.result()?.page ?? 0) > 0);
  protected readonly hasNext = computed(() => {
    const result = this.result();
    return result !== null && result.page + 1 < result.totalPages;
  });

  constructor() {
    this.load(0);
  }

  protected search(): void {
    this.load(0);
  }

  protected reset(): void {
    this.filters.reset();
    this.load(0);
  }

  protected showPending(): void {
    this.filters.patchValue({ status: 'PENDING_APPROVAL', role: '', q: '' });
    this.load(0);
  }

  protected goToPage(page: number): void {
    this.load(page);
  }

  protected approve(user: User): void {
    this.act(user.id, this.users.updateStatus(user.id, 'ACTIVE'), `${user.fullName} is now active.`);
  }

  protected block(user: User): void {
    this.act(user.id, this.users.updateStatus(user.id, 'BLOCKED'), `${user.fullName} was blocked.`);
  }

  protected askDelete(id: number): void {
    this.confirmDeleteId.set(id);
  }

  protected keep(): void {
    this.confirmDeleteId.set(null);
  }

  protected remove(user: User): void {
    this.act(user.id, this.users.delete(user.id), `${user.fullName} was deleted.`);
  }

  private act(id: number, call: Observable<unknown>, success: string): void {
    this.busyId.set(id);
    this.errorMessage.set(null);
    this.notice.set(null);
    call.subscribe({
      next: () => {
        this.notice.set(success);
        this.busyId.set(null);
        this.confirmDeleteId.set(null);
        this.load(this.currentPage());
      },
      error: (error: unknown) => {
        this.errorMessage.set(toApiError(error).message);
        this.busyId.set(null);
        this.confirmDeleteId.set(null);
      },
    });
  }

  private load(page: number): void {
    this.loading.set(true);
    const { q, status, role } = this.filters.getRawValue();
    this.users
      .list({ q, status: status as UserStatus | '', role: role as Role | '', page, size: PAGE_SIZE })
      .subscribe({
        next: (result) => {
          this.result.set(result);
          this.currentPage.set(result.page);
          this.loading.set(false);
        },
        error: (error: unknown) => {
          this.errorMessage.set(toApiError(error).message);
          this.loading.set(false);
        },
      });
  }
}
