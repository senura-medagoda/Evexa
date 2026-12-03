import { ChangeDetectionStrategy, Component } from '@angular/core';
import { RouterLink } from '@angular/router';

@Component({
  selector: 'app-not-found',
  imports: [RouterLink],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <section class="card form-card text-center">
      <span class="icon-block mx-auto mb-4">
        <svg class="icon" aria-hidden="true"><use href="evexa-icons.svg#ticket" /></svg>
      </span>
      <h1 class="page-title">Page not found</h1>
      <a routerLink="/events" class="btn-primary mt-5">Browse events</a>
    </section>
  `,
})
export class NotFoundComponent {}
