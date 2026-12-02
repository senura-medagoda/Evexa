import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import {
  Booking,
  BookingStatus,
  BookingSummary,
  CheckoutRequest,
  CheckoutResponse,
  HoldSeatsRequest,
  PageResponse,
  Ticket,
} from '../models/api.models';

@Injectable({ providedIn: 'root' })
export class BookingService {
  private readonly http = inject(HttpClient);

  hold(request: HoldSeatsRequest): Observable<Booking> {
    return this.http.post<Booking>('/api/v1/bookings', request);
  }

  get(id: number): Observable<Booking> {
    return this.http.get<Booking>(`/api/v1/bookings/${id}`);
  }

  list(status: BookingStatus | '', page: number, size: number): Observable<PageResponse<BookingSummary>> {
    let params = new HttpParams().set('page', page).set('size', size);
    if (status !== '') {
      params = params.set('status', status);
    }
    return this.http.get<PageResponse<BookingSummary>>('/api/v1/bookings', { params });
  }

  checkout(id: number, request: CheckoutRequest): Observable<CheckoutResponse> {
    return this.http.post<CheckoutResponse>(`/api/v1/bookings/${id}/checkout`, request);
  }

  /** Releases an unpaid hold. */
  release(id: number): Observable<void> {
    return this.http.delete<void>(`/api/v1/bookings/${id}`);
  }

  /** Cancels a paid booking; the refund follows. */
  cancel(id: number): Observable<Booking> {
    return this.http.post<Booking>(`/api/v1/bookings/${id}/cancel`, {});
  }

  tickets(bookingId: number): Observable<Ticket[]> {
    return this.http.get<Ticket[]>(`/api/v1/bookings/${bookingId}/tickets`);
  }

  /** The QR image needs our Bearer token, so we download it as a blob instead of using <img src>. */
  qr(ticketId: number): Observable<Blob> {
    return this.http.get(`/api/v1/tickets/${ticketId}/qr`, { responseType: 'blob' });
  }
}
