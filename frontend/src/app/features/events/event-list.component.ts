import { TitleCasePipe } from '@angular/common';
import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  computed,
  inject,
  signal,
} from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { NonNullableFormBuilder, ReactiveFormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { Subscription } from 'rxjs';
import {
  EVENT_CATEGORIES,
  EventCategory,
  EventSummary,
  PageResponse,
} from '../../core/models/api.models';
import { AuthService } from '../../core/services/auth.service';
import { EventService } from '../../core/services/event.service';
import { toApiError } from '../../core/util/api-error';
import { EventCardComponent } from './event-card.component';
import { CATEGORY_ICONS } from './event-category';

const PAGE_SIZE = 9;

@Component({
  selector: 'app-event-list',
  imports: [ReactiveFormsModule, RouterLink, TitleCasePipe, EventCardComponent],
  templateUrl: './event-list.component.html',
  styleUrl: './event-list.component.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class EventListComponent {
  protected readonly auth = inject(AuthService);
  private readonly eventService = inject(EventService);
  private readonly fb = inject(NonNullableFormBuilder);
  private readonly destroyRef = inject(DestroyRef);
  private searchRequest?: Subscription;

  protected readonly categories = EVENT_CATEGORIES;
  protected readonly categoryIcons = CATEGORY_ICONS;
  protected readonly filters = this.fb.group({
    q: [''],
    category: this.fb.control<EventCategory | ''>(''),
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

  protected selectCategory(category: EventCategory | ''): void {
    this.filters.controls.category.setValue(category);
    this.search();
  }

  protected reset(): void {
    this.filters.reset();
    this.load(0);
  }

  protected goToPage(page: number): void {
    this.load(page);
  }

  private load(page: number): void {
    this.searchRequest?.unsubscribe();
    this.loading.set(true);
    this.errorMessage.set(null);
    const { q, category, city } = this.filters.getRawValue();

    this.searchRequest = this.eventService
      .search({ q, category, city, page, size: PAGE_SIZE })
      .pipe(takeUntilDestroyed(this.destroyRef))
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
