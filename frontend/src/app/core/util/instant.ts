/** Parses the server's ISO instants ("2026-11-27T08:40:29.289319Z"), trimming microseconds to milliseconds. */
export function parseInstant(value: string): number {
  return Date.parse(value.replace(/(\.\d{3})\d+/, '$1'));
}
