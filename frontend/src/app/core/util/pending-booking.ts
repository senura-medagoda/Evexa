const KEY = 'evexa.pendingBooking';

/** Remembers which booking we sent to PayHere, because the page is reloaded when the customer comes back. */
export function savePendingBooking(id: number): void {
  try {
    sessionStorage.setItem(KEY, String(id));
  } catch {
    // storage unavailable: the return page will fall back to "see My bookings"
  }
}

export function readPendingBooking(): number | null {
  try {
    const raw = sessionStorage.getItem(KEY);
    const id = raw === null ? NaN : Number(raw);
    return Number.isInteger(id) && id > 0 ? id : null;
  } catch {
    return null;
  }
}

export function clearPendingBooking(): void {
  try {
    sessionStorage.removeItem(KEY);
  } catch {
    // nothing to do
  }
}
