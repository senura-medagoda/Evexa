import { EventSeat } from '../../core/models/api.models';

export interface SeatRow {
  label: string;
  seats: EventSeat[];
}

export interface SeatSection {
  name: string;
  categoryName: string;
  price: number;
  rows: SeatRow[];
}

/** Turns the API's flat seat list into sections, rows and seats in display order. */
export function groupSeats(seats: readonly EventSeat[]): SeatSection[] {
  const sections = new Map<string, SeatSection>();
  for (const seat of seats) {
    let section = sections.get(seat.sectionName);
    if (section === undefined) {
      section = { name: seat.sectionName, categoryName: seat.categoryName, price: seat.price, rows: [] };
      sections.set(seat.sectionName, section);
    }
    let row = section.rows.find((r) => r.label === seat.rowLabel);
    if (row === undefined) {
      row = { label: seat.rowLabel, seats: [] };
      section.rows.push(row);
    }
    row.seats.push(seat);
  }
  for (const section of sections.values()) {
    section.rows.sort((a, b) => a.label.localeCompare(b.label));
    for (const row of section.rows) {
      row.seats.sort((a, b) => a.seatNumber - b.seatNumber);
    }
  }
  return [...sections.values()];
}

/** Adds prices in whole cents so decimals like 0.1 + 0.2 never drift. */
export function totalCents(seats: readonly EventSeat[]): number {
  return seats.reduce((sum, seat) => sum + Math.round(seat.price * 100), 0);
}
