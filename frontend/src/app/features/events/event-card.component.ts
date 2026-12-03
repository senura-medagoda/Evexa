import { DatePipe, TitleCasePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, input } from '@angular/core';
import { RouterLink } from '@angular/router';
import { EventSummary } from '../../core/models/api.models';
import { EventPosterComponent } from './event-poster.component';

@Component({
  selector: 'app-event-card',
  imports: [RouterLink, DatePipe, TitleCasePipe, EventPosterComponent],
  template: `
    @let e = event();
    <a class="event-card" [routerLink]="['/events', e.id]">
      <div class="event-card-media">
        <app-event-poster [src]="e.posterUrl" [category]="e.category" />
        <span class="category-label">{{ e.category | titlecase }}</span>
      </div>
      <div class="event-card-body">
        <h3>{{ e.title }}</h3>
        <p>
          <svg class="icon" aria-hidden="true"><use href="evexa-icons.svg#calendar" /></svg>
          <time [attr.datetime]="e.startTime">{{
            e.startTime | date: 'EEE, d MMM y · h:mm a'
          }}</time>
        </p>
        <p>
          <svg class="icon" aria-hidden="true"><use href="evexa-icons.svg#pin" /></svg>
          <span>{{ e.venueName }}, {{ e.city }}</span>
        </p>
      </div>
    </a>
  `,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class EventCardComponent {
  readonly event = input.required<EventSummary>();
}
