import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { AuthService } from '../../core/services/auth.service';

@Component({
  selector: 'app-profile',
  imports: [DatePipe],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <section class="mx-auto max-w-md rounded-xl bg-white p-8 shadow-sm ring-1 ring-slate-200">
      <h1 class="text-2xl font-bold">My profile</h1>
      @if (auth.user(); as user) {
        <dl class="mt-6 space-y-3 text-sm">
          <div>
            <dt class="font-medium text-slate-500">Name</dt>
            <dd>{{ user.fullName }}</dd>
          </div>
          <div>
            <dt class="font-medium text-slate-500">Email</dt>
            <dd>{{ user.email }}</dd>
          </div>
          <div>
            <dt class="font-medium text-slate-500">Role</dt>
            <dd>{{ user.role }}</dd>
          </div>
          <div>
            <dt class="font-medium text-slate-500">Member since</dt>
            <dd>{{ user.createdAt | date: 'd MMM y' }}</dd>
          </div>
        </dl>
      }
    </section>
  `,
})
export class ProfileComponent {
  protected readonly auth = inject(AuthService);
}
