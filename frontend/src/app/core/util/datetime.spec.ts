import { describe, expect, it } from 'vitest';
import { fromLocalInput, toLocalInput } from './datetime';

describe('datetime helpers', () => {
  it('round-trips an instant through the datetime-local text (to the minute)', () => {
    const iso = '2027-03-05T09:30:00.000Z';
    expect(fromLocalInput(toLocalInput(iso))).toBe(iso);
  });

  it('formats like a datetime-local value', () => {
    expect(toLocalInput('2027-03-05T09:30:00.123456Z')).toMatch(/^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}$/);
  });
});
