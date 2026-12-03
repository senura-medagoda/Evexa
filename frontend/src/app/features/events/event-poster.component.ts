import { ChangeDetectionStrategy, Component, input, signal } from '@angular/core';
import { EventCategory } from '../../core/models/api.models';
import { CATEGORY_ICONS } from './event-category';

@Component({
  selector: 'app-event-poster',
  template: `
    <div class="event-poster" [attr.data-category]="category()">
      @if (src() && failedUrl() !== src()) {
        <img
          [src]="src()"
          [alt]="alt()"
          [attr.loading]="priority() ? 'eager' : 'lazy'"
          [attr.fetchpriority]="priority() ? 'high' : 'auto'"
          (error)="failedUrl.set(src())"
        />
      } @else {
        <svg class="icon" aria-hidden="true">
          <use [attr.href]="'evexa-icons.svg#' + icons[category()]" />
        </svg>
      }
    </div>
  `,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class EventPosterComponent {
  readonly src = input.required<string | null>();
  readonly category = input.required<EventCategory>();
  readonly alt = input('');
  readonly priority = input(false);

  protected readonly icons = CATEGORY_ICONS;
  protected readonly failedUrl = signal<string | null>(null);
}
