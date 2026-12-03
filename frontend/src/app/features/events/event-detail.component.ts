import { CurrencyPipe, DatePipe, TitleCasePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { EventDetail } from '../../core/models/api.models';
import { EventService } from '../../core/services/event.service';
import { toApiError } from '../../core/util/api-error';
import { StatusBadgeComponent } from '../../shared/status-badge.component';
import { SeatPickerComponent } from '../booking/seat-picker.component';
import { EventPosterComponent } from './event-poster.component';

@Component({
  selector: 'app-event-detail',
  imports: [
    RouterLink,
    DatePipe,
    CurrencyPipe,
    TitleCasePipe,
    SeatPickerComponent,
    EventPosterComponent,
    StatusBadgeComponent,
  ],
  templateUrl: './event-detail.component.html',
  styleUrl: './event-detail.component.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class EventDetailComponent {
  private readonly route = inject(ActivatedRoute);
  private readonly eventService = inject(EventService);

  protected readonly event = signal<EventDetail | null>(null);
  protected readonly loading = signal(true);
  protected readonly errorMessage = signal<string | null>(null);

  constructor() {
    const id = Number(this.route.snapshot.paramMap.get('id'));
    if (!Number.isInteger(id) || id <= 0) {
      this.errorMessage.set('That event link is not valid.');
      this.loading.set(false);
      return;
    }
    this.eventService.get(id).subscribe({
      next: (event) => {
        this.event.set(event);
        this.loading.set(false);
      },
      error: (error: unknown) => {
        this.errorMessage.set(toApiError(error).message);
        this.loading.set(false);
      },
    });
  }
}
