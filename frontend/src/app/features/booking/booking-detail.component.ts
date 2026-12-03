import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, DestroyRef, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { Booking, Ticket } from '../../core/models/api.models';
import { BookingService } from '../../core/services/booking.service';
import { toApiError } from '../../core/util/api-error';
import { StatusBadgeComponent } from '../../shared/status-badge.component';
import { BookingItemsComponent } from './booking-items.component';

@Component({
  selector: 'app-booking-detail',
  imports: [RouterLink, DatePipe, StatusBadgeComponent, BookingItemsComponent],
  templateUrl: './booking-detail.component.html',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class BookingDetailComponent {
  private readonly bookingService = inject(BookingService);
  private readonly destroyRef = inject(DestroyRef);
  private readonly bookingId = Number(inject(ActivatedRoute).snapshot.paramMap.get('id'));

  protected readonly booking = signal<Booking | null>(null);
  protected readonly tickets = signal<Ticket[]>([]);
  protected readonly ticketsLoading = signal(false);
  protected readonly qrUrls = signal<Record<number, string>>({});
  protected readonly unavailableQrIds = signal<ReadonlySet<number>>(new Set());
  protected readonly loading = signal(true);
  protected readonly errorMessage = signal<string | null>(null);
  protected readonly notice = signal<string | null>(null);
  protected readonly confirmingCancel = signal(false);
  protected readonly cancelling = signal(false);

  constructor() {
    // Free the QR image memory when the page is closed.
    this.destroyRef.onDestroy(() => {
      Object.values(this.qrUrls()).forEach((url) => URL.revokeObjectURL(url));
    });

    if (!Number.isInteger(this.bookingId) || this.bookingId <= 0) {
      this.errorMessage.set('That booking link is not valid.');
      this.loading.set(false);
      return;
    }
    this.bookingService
      .get(this.bookingId)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (booking) => {
          this.booking.set(booking);
          this.loading.set(false);
          if (booking.status === 'CONFIRMED') {
            this.loadTickets();
          }
        },
        error: (error: unknown) => {
          this.errorMessage.set(toApiError(error).message);
          this.loading.set(false);
        },
      });
  }

  protected askCancel(): void {
    this.confirmingCancel.set(true);
  }

  protected keepBooking(): void {
    this.confirmingCancel.set(false);
  }

  protected cancel(): void {
    this.cancelling.set(true);
    this.errorMessage.set(null);
    this.bookingService.cancel(this.bookingId).subscribe({
      next: (booking) => {
        this.booking.set(booking);
        this.tickets.set([]);
        this.confirmingCancel.set(false);
        this.cancelling.set(false);
        this.notice.set('Your booking was cancelled and a refund has been requested.');
      },
      error: (error: unknown) => {
        this.errorMessage.set(toApiError(error).message);
        this.confirmingCancel.set(false);
        this.cancelling.set(false);
      },
    });
  }

  private loadTickets(): void {
    this.ticketsLoading.set(true);
    this.bookingService
      .tickets(this.bookingId)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (tickets) => {
          this.tickets.set(tickets);
          this.ticketsLoading.set(false);
          for (const ticket of tickets) {
            this.bookingService
              .qr(ticket.id)
              .pipe(takeUntilDestroyed(this.destroyRef))
              .subscribe({
                next: (blob) =>
                  this.qrUrls.update((urls) => ({
                    ...urls,
                    [ticket.id]: URL.createObjectURL(blob),
                  })),
                error: () => this.unavailableQrIds.update((ids) => new Set([...ids, ticket.id])),
              });
          }
        },
        error: (error: unknown) => {
          this.errorMessage.set(toApiError(error).message);
          this.ticketsLoading.set(false);
        },
      });
  }
}
