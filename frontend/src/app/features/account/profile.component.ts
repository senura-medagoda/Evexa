import { DatePipe, TitleCasePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { AuthService } from '../../core/services/auth.service';

@Component({
  selector: 'app-profile',
  imports: [DatePipe, TitleCasePipe],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <section class="card mx-auto max-w-2xl border-t-accent">
      <h1 class="page-title">My profile</h1>
      @if (auth.user(); as user) {
        <div class="mt-6 flex items-center gap-3">
          <span class="icon-block"
            ><svg class="icon" aria-hidden="true"><use href="evexa-icons.svg#user" /></svg
          ></span>
          <div>
            <p class="text-lg font-bold">{{ user.fullName }}</p>
            <p class="text-sm text-muted">{{ user.role | titlecase }}</p>
          </div>
        </div>
        <dl class="mt-5 grid gap-4 border-t border-line pt-5 sm:grid-cols-2">
          <div>
            <dt class="label text-muted">Email</dt>
            <dd class="mt-1">{{ user.email }}</dd>
          </div>
          <div>
            <dt class="label text-muted">Member since</dt>
            <dd class="mt-1">{{ user.createdAt | date: 'd MMM y' }}</dd>
          </div>
        </dl>
      }
    </section>
  `,
})
export class ProfileComponent {
  protected readonly auth = inject(AuthService);
}
