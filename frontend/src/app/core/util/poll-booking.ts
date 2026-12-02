import { EMPTY, Observable, catchError, exhaustMap, take, takeWhile, timer } from 'rxjs';
import { Booking } from '../models/api.models';

/**
 * Asks the server for the booking every `intervalMs` until it is no longer PENDING
 * (PayHere confirms payments through a webhook, so the browser has to wait for it).
 * Emits every answer; completes after a settled answer or after `maxAttempts` polls.
 */
export function pollUntilSettled(
  fetch: () => Observable<Booking>,
  intervalMs: number,
  maxAttempts: number,
): Observable<Booking> {
  return timer(0, intervalMs).pipe(
    take(maxAttempts),
    exhaustMap(() => fetch().pipe(catchError(() => EMPTY))), // a failed poll is simply skipped
    takeWhile((booking) => booking.status === 'PENDING', true),
  );
}
