import { CurrencyPipe, DatePipe, TitleCasePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import {
  BOOKING_STATUSES,
  BookingStatus,
  BookingSummary,
  PageResponse,
} from '../../core/models/api.models';
import { BookingService } from '../../core/services/booking.service';
import { toApiError } from '../../core/util/api-error';
import { StatusBadgeComponent } from '../../shared/status-badge.component';

const PAGE_SIZE = 10;

@Component({
  selector: 'app-my-bookings',
  imports: [
    ReactiveFormsModule,
    RouterLink,
    DatePipe,
    CurrencyPipe,
    TitleCasePipe,
    StatusBadgeComponent,
  ],
  templateUrl: './my-bookings.component.html',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class MyBookingsComponent {
  private readonly bookingService = inject(BookingService);
  private readonly fb = inject(NonNullableFormBuilder);

  protected readonly statuses = BOOKING_STATUSES;
  protected readonly filter = this.fb.group({ status: [''] });

  protected readonly result = signal<PageResponse<BookingSummary> | null>(null);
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

  protected apply(): void {
    this.load(0);
  }

  protected goToPage(page: number): void {
    this.load(page);
  }

  private load(page: number): void {
    this.loading.set(true);
    this.errorMessage.set(null);
    const status = this.filter.getRawValue().status as BookingStatus | '';
    this.bookingService.list(status, page, PAGE_SIZE).subscribe({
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
