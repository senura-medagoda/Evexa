import { lastValueFrom, of, toArray } from 'rxjs';
import { describe, expect, it } from 'vitest';
import { Booking, BookingStatus } from '../models/api.models';
import { pollUntilSettled } from './poll-booking';

const booking = (status: BookingStatus): Booking => ({
  id: 1, eventId: 1, eventTitle: 'E', status, totalAmount: 1, currency: 'LKR',
  expiresAt: null, confirmedAt: null, items: [], createdAt: '2026-01-01T00:00:00Z',
});

describe('pollUntilSettled', () => {
  it('stops as soon as the booking is no longer pending', async () => {
    const answers: BookingStatus[] = ['PENDING', 'PENDING', 'CONFIRMED', 'CONFIRMED'];
    let call = 0;
    const result = await lastValueFrom(
      pollUntilSettled(() => of(booking(answers[call++])), 5, 10).pipe(toArray()),
    );
    expect(result.map((b) => b.status)).toEqual(['PENDING', 'PENDING', 'CONFIRMED']);
    expect(call).toBe(3);
  });

  it('gives up after the maximum number of attempts', async () => {
    let call = 0;
    const result = await lastValueFrom(
      pollUntilSettled(() => { call++; return of(booking('PENDING')); }, 5, 3).pipe(toArray()),
    );
    expect(result).toHaveLength(3);
    expect(call).toBe(3);
  });
});
