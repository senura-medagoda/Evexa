import { CurrencyPipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, OnInit, computed, inject, input, signal } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { EventSeat } from '../../core/models/api.models';
import { AuthService } from '../../core/services/auth.service';
import { BookingService } from '../../core/services/booking.service';
import { EventService } from '../../core/services/event.service';
import { toApiError } from '../../core/util/api-error';
import { groupSeats, totalCents } from './seat-map.util';

const MAX_SEATS = 6;

@Component({
  selector: 'app-seat-picker',
  imports: [RouterLink, CurrencyPipe],
  templateUrl: './seat-picker.component.html',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class SeatPickerComponent implements OnInit {
  readonly eventId = input.required<number>();

  protected readonly auth = inject(AuthService);
  private readonly eventService = inject(EventService);
  private readonly bookingService = inject(BookingService);
  private readonly router = inject(Router);

  protected readonly maxSeats = MAX_SEATS;
  protected readonly seats = signal<EventSeat[]>([]);
  protected readonly loading = signal(true);
  protected readonly errorMessage = signal<string | null>(null);
  protected readonly notice = signal<string | null>(null);
  protected readonly holding = signal(false);
  private readonly selectedIds = signal<ReadonlySet<number>>(new Set());

  protected readonly sections = computed(() => groupSeats(this.seats()));
  protected readonly selectedSeats = computed(() =>
    this.seats().filter((seat) => this.selectedIds().has(seat.id)),
  );
  protected readonly total = computed(() => totalCents(this.selectedSeats()) / 100);
  protected readonly returnUrl = computed(() => `/events/${this.eventId()}`);

  ngOnInit(): void {
    this.loadSeats();
  }

  protected isSelected(seat: EventSeat): boolean {
    return this.selectedIds().has(seat.id);
  }

  protected toggle(seat: EventSeat): void {
    if (seat.status !== 'AVAILABLE') {
      return;
    }
    this.notice.set(null);
    const next = new Set(this.selectedIds());
    if (next.has(seat.id)) {
      next.delete(seat.id);
    } else if (next.size >= MAX_SEATS) {
      this.notice.set(`You can book at most ${MAX_SEATS} seats at a time.`);
      return;
    } else {
      next.add(seat.id);
    }
    this.selectedIds.set(next);
  }

  protected seatClass(seat: EventSeat): string {
    const base = 'h-8 w-8 rounded text-xs font-medium ';
    if (this.isSelected(seat)) {
      return base + 'bg-indigo-600 text-white';
    }
    switch (seat.status) {
      case 'AVAILABLE':
        return base + 'border border-indigo-300 bg-white hover:bg-indigo-50';
      case 'HELD':
        return base + 'cursor-not-allowed bg-amber-200 text-amber-900';
      case 'SOLD':
        return base + 'cursor-not-allowed bg-slate-300 text-slate-500';
    }
  }

  protected seatLabel(seat: EventSeat): string {
    return `Row ${seat.rowLabel}, seat ${seat.seatNumber}, ${seat.status.toLowerCase()}`;
  }

  protected hold(): void {
    const seatIds = [...this.selectedIds()];
    if (seatIds.length === 0) {
      return;
    }
    this.holding.set(true);
    this.errorMessage.set(null);
    this.bookingService.hold({ eventId: this.eventId(), seatIds }).subscribe({
      next: (booking) => {
        void this.router.navigate(['/checkout', booking.id]);
      },
      error: (error: unknown) => {
        this.errorMessage.set(toApiError(error).message);
        this.holding.set(false);
        this.loadSeats(); // somebody may have taken a seat first
      },
    });
  }

  private loadSeats(): void {
    this.eventService.seats(this.eventId()).subscribe({
      next: (seats) => {
        const stillFree = new Set(seats.filter((s) => s.status === 'AVAILABLE').map((s) => s.id));
        const kept = [...this.selectedIds()].filter((id) => stillFree.has(id));
        if (kept.length !== this.selectedIds().size) {
          this.notice.set('Some seats you picked were taken by someone else and were removed from your selection.');
          this.selectedIds.set(new Set(kept));
        }
        this.seats.set(seats);
        this.loading.set(false);
      },
      error: (error: unknown) => {
        this.errorMessage.set(toApiError(error).message);
        this.loading.set(false);
      },
    });
  }
}
