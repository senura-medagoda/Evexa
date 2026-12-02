const pad = (n: number): string => n.toString().padStart(2, '0');

/** Turns a server instant into the "yyyy-MM-ddTHH:mm" text a <input type="datetime-local"> wants (local time). */
export function toLocalInput(iso: string): string {
  const d = new Date(iso.replace(/(\.\d{3})\d+/, '$1'));
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}T${pad(d.getHours())}:${pad(d.getMinutes())}`;
}

/** Turns the local text from a datetime-local input into an ISO instant the API accepts. */
export function fromLocalInput(value: string): string {
  return new Date(value).toISOString();
}
