import { describe, expect, it } from 'vitest';
import { EventSeat } from '../../core/models/api.models';
import { groupSeats, totalCents } from './seat-map.util';

const seat = (id: number, section: string, row: string, number: number, price = 1000): EventSeat => ({
  id,
  sectionName: section,
  rowLabel: row,
  seatNumber: number,
  categoryName: 'Standard',
  price,
  status: 'AVAILABLE',
});

describe('seat map helpers', () => {
  it('groups seats into sections, rows and ordered seats', () => {
    const sections = groupSeats([seat(3, 'Floor', 'B', 1), seat(2, 'Floor', 'A', 2), seat(1, 'Floor', 'A', 1), seat(4, 'Balcony', 'A', 1)]);
    expect(sections.map((s) => s.name)).toEqual(['Floor', 'Balcony']);
    expect(sections[0].rows.map((r) => r.label)).toEqual(['A', 'B']);
    expect(sections[0].rows[0].seats.map((s) => s.seatNumber)).toEqual([1, 2]);
  });

  it('adds prices without floating point drift', () => {
    expect(totalCents([seat(1, 'S', 'A', 1, 0.1), seat(2, 'S', 'A', 2, 0.2)])).toBe(30);
    expect(totalCents([seat(1, 'S', 'A', 1, 2500.5), seat(2, 'S', 'A', 2, 2500.5)])).toBe(500100);
  });
});
