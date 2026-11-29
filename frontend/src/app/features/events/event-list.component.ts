import { DatePipe, TitleCasePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import {
  EVENT_CATEGORIES,
  EventCategory,
  EventSummary,
  PageResponse,
} from '../../core/models/api.models';
import { EventService } from '../../core/services/event.service';
import { toApiError } from '../../core/util/api-error';

const PAGE_SIZE = 9;

@Component({
  selector: 'app-event-list',
  imports: [ReactiveFormsModule, RouterLink, DatePipe, TitleCasePipe],
  templateUrl: './event-list.component.html',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class EventListComponent {
  private readonly eventService = inject(EventService);
  private readonly fb = inject(NonNullableFormBuilder);

  protected readonly categories = EVENT_CATEGORIES;
  protected readonly filters = this.fb.group({
    q: [''],
    category: [''],
    city: [''],
  });

  protected readonly result = signal<PageResponse<EventSummary> | null>(null);
  protected readonly loading = signal(false);
  protected readonly errorMessage = signal<string | null>(null);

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

  protected goToPage(page: number): void {
    this.load(page);
  }

  private load(page: number): void {
    this.loading.set(true);
    this.errorMessage.set(null);
    const { q, category, city } = this.filters.getRawValue();

    this.eventService
      .search({ q, category: category as EventCategory | '', city, page, size: PAGE_SIZE })
      .subscribe({
        next: (result) => {
          this.result.set(result);
          this.loading.set(false);
        },
        error: (error: unknown) => {
          this.errorMessage.set(toApiError(error).message);
          this.loading.set(false);
        },
      });
  }
}
