import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import { BookingService } from './booking.service';

describe('BookingService', () => {
  let service: BookingService;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    service = TestBed.inject(BookingService);
    http = TestBed.inject(HttpTestingController);
  });
  afterEach(() => http.verify());

  it('holds seats with the event id and seat ids', () => {
    service.hold({ eventId: 4, seatIds: [1, 2] }).subscribe();
    const req = http.expectOne('/api/v1/bookings');
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual({ eventId: 4, seatIds: [1, 2] });
    req.flush({});
  });

  it('lists bookings with a status filter only when one is chosen', () => {
    service.list('CONFIRMED', 1, 10).subscribe();
    const filtered = http.expectOne((r) => r.url === '/api/v1/bookings');
    expect(filtered.request.params.get('status')).toBe('CONFIRMED');
    expect(filtered.request.params.get('page')).toBe('1');
    filtered.flush({});

    service.list('', 0, 10).subscribe();
    const all = http.expectOne((r) => r.url === '/api/v1/bookings');
    expect(all.request.params.has('status')).toBe(false);
    all.flush({});
  });

  it('downloads the QR image as a blob', () => {
    service.qr(7).subscribe();
    const req = http.expectOne('/api/v1/tickets/7/qr');
    expect(req.request.responseType).toBe('blob');
    req.flush(new Blob());
  });
});
