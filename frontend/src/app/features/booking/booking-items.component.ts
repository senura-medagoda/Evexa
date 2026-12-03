import { CurrencyPipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, input } from '@angular/core';
import { Booking } from '../../core/models/api.models';

@Component({
  selector: 'app-booking-items',
  imports: [CurrencyPipe],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @let order = booking();
    <p class="mt-2 text-sm text-muted">
      {{ order.items.length }} {{ order.items.length === 1 ? 'ticket' : 'tickets' }}
    </p>
    <ul class="mt-3 divide-y divide-line border-y border-line text-sm" aria-label="Booked seats">
      @for (item of order.items; track item.id) {
        <li class="flex flex-wrap items-start justify-between gap-x-3 gap-y-1 py-3">
          <div class="min-w-0">
            <p class="font-semibold">{{ item.categoryName }}</p>
            <p class="text-muted">
              {{ item.sectionName }}, row {{ item.rowLabel }}, seat {{ item.seatNumber }}
            </p>
          </div>
          <span class="shrink-0 font-medium">{{
            item.price | currency: order.currency : 'code' : '1.2-2'
          }}</span>
        </li>
      }
    </ul>
    <p class="mt-4 flex flex-wrap items-baseline justify-between gap-2 text-lg font-bold">
      <span>Total</span>
      <span class="text-accent">{{
        order.totalAmount | currency: order.currency : 'code' : '1.2-2'
      }}</span>
    </p>
  `,
})
export class BookingItemsComponent {
  readonly booking = input.required<Booking>();
}
