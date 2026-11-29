import { ChangeDetectionStrategy, Component } from '@angular/core';
import { RouterLink } from '@angular/router';

@Component({
  selector: 'app-not-found',
  imports: [RouterLink],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <section class="py-16 text-center">
      <h1 class="text-4xl font-bold">404</h1>
      <p class="mt-2 text-slate-600">We could not find that page.</p>
      <a routerLink="/events" class="mt-6 inline-block font-medium text-indigo-600 hover:underline"
        >Back to events</a
      >
    </section>
  `,
})
export class NotFoundComponent {}
