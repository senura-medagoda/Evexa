import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { ActivatedRoute } from '@angular/router';
import { AuthService } from '../../core/services/auth.service';

/** Placeholder dashboard shared by all roles; each route supplies its own heading and text. */
@Component({
  selector: 'app-dashboard',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <section class="rounded-xl bg-white p-8 shadow-sm ring-1 ring-slate-200">
      <h1 class="text-2xl font-bold">{{ heading }}</h1>
      @if (auth.user(); as user) {
        <p class="mt-2 text-slate-600">Signed in as {{ user.fullName }} ({{ user.role }}).</p>
      }
      <p class="mt-4 rounded-md bg-amber-50 p-3 text-sm text-amber-800">{{ description }}</p>
    </section>
  `,
})
export class DashboardComponent {
  protected readonly auth = inject(AuthService);
  private readonly data = inject(ActivatedRoute).snapshot.data;
  protected readonly heading = (this.data['heading'] as string | undefined) ?? 'Dashboard';
  protected readonly description = (this.data['description'] as string | undefined) ?? '';
}
