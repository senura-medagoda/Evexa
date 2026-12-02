import { ChangeDetectionStrategy, Component, DestroyRef, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { Booking } from '../../core/models/api.models';
import { BookingService } from '../../core/services/booking.service';
import { clearPendingBooking, readPendingBooking } from '../../core/util/pending-booking';
import { pollUntilSettled } from '../../core/util/poll-booking';

type ViewState = 'checking' | 'confirmed' | 'failed' | 'timeout' | 'cancelled' | 'unknown';

const POLL_INTERVAL_MS = 3000;
const POLL_ATTEMPTS = 20; // about one minute

/** Where PayHere sends the customer back to (return URL and cancel URL). */
@Component({
  selector: 'app-payment-return',
  imports: [RouterLink],
  templateUrl: './payment-return.component.html',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class PaymentReturnComponent {
  private readonly bookingService = inject(BookingService);
  private readonly destroyRef = inject(DestroyRef);

  protected readonly bookingId = readPendingBooking();
  protected readonly booking = signal<Booking | null>(null);
  protected readonly state = signal<ViewState>('checking');

  constructor() {
    const cancelled = inject(ActivatedRoute).snapshot.data['outcome'] === 'cancelled';
    if (this.bookingId === null) {
      this.state.set('unknown');
    } else if (cancelled) {
      this.state.set('cancelled');
    } else {
      this.startPolling(this.bookingId);
    }
  }

  protected checkAgain(): void {
    if (this.bookingId !== null) {
      this.startPolling(this.bookingId);
    }
  }

  private startPolling(id: number): void {
    this.state.set('checking');
    pollUntilSettled(() => this.bookingService.get(id), POLL_INTERVAL_MS, POLL_ATTEMPTS)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (booking) => this.booking.set(booking),
        complete: () => this.finish(),
      });
  }

  private finish(): void {
    const status = this.booking()?.status;
    if (status === 'CONFIRMED') {
      clearPendingBooking();
      this.state.set('confirmed');
    } else if (status === 'EXPIRED' || status === 'CANCELLED') {
      this.state.set('failed');
    } else {
      this.state.set('timeout');
    }
  }
}
