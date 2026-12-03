import { CurrencyPipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { Booking } from '../../core/models/api.models';
import { BookingService } from '../../core/services/booking.service';
import { toApiError } from '../../core/util/api-error';
import { savePendingBooking } from '../../core/util/pending-booking';
import { submitPayHereForm } from '../../core/util/payhere-form';
import { CountdownComponent } from '../../shared/countdown.component';
import { BookingItemsComponent } from './booking-items.component';

@Component({
  selector: 'app-checkout',
  imports: [
    ReactiveFormsModule,
    RouterLink,
    CurrencyPipe,
    CountdownComponent,
    BookingItemsComponent,
  ],
  templateUrl: './checkout.component.html',
  styleUrl: './checkout.component.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class CheckoutComponent {
  private readonly bookingService = inject(BookingService);
  private readonly router = inject(Router);
  private readonly fb = inject(NonNullableFormBuilder);
  private readonly bookingId = Number(inject(ActivatedRoute).snapshot.paramMap.get('id'));

  protected readonly booking = signal<Booking | null>(null);
  protected readonly loading = signal(true);
  protected readonly errorMessage = signal<string | null>(null);
  protected readonly expired = signal(false);
  protected readonly submitting = signal(false);
  protected readonly releasing = signal(false);

  protected readonly form = this.fb.group({
    phone: ['', [Validators.required, Validators.maxLength(20)]],
    address: ['', [Validators.required, Validators.maxLength(200)]],
    city: ['', [Validators.required, Validators.maxLength(60)]],
  });

  constructor() {
    if (!Number.isInteger(this.bookingId) || this.bookingId <= 0) {
      this.errorMessage.set('That booking link is not valid.');
      this.loading.set(false);
      return;
    }
    this.bookingService.get(this.bookingId).subscribe({
      next: (booking) => {
        this.booking.set(booking);
        this.loading.set(false);
      },
      error: (error: unknown) => {
        this.errorMessage.set(toApiError(error).message);
        this.loading.set(false);
      },
    });
  }

  protected onExpired(): void {
    this.expired.set(true);
  }

  protected pay(): void {
    if (
      this.booking()?.status !== 'PENDING' ||
      this.expired() ||
      this.submitting() ||
      this.releasing()
    ) {
      return;
    }
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    this.submitting.set(true);
    this.errorMessage.set(null);
    this.bookingService.checkout(this.bookingId, this.form.getRawValue()).subscribe({
      next: (checkout) => {
        savePendingBooking(this.bookingId); // the page reloads when PayHere sends the customer back
        submitPayHereForm(checkout); // the browser leaves for PayHere here
      },
      error: (error: unknown) => {
        this.errorMessage.set(toApiError(error).message);
        this.submitting.set(false);
      },
    });
  }

  protected release(): void {
    const booking = this.booking();
    if (booking?.status !== 'PENDING' || this.submitting() || this.releasing()) {
      return;
    }
    this.releasing.set(true);
    this.errorMessage.set(null);
    this.bookingService.release(this.bookingId).subscribe({
      next: () => {
        void this.router.navigate(['/events', booking.eventId]);
      },
      error: (error: unknown) => {
        this.errorMessage.set(toApiError(error).message);
        this.releasing.set(false);
      },
    });
  }
}
