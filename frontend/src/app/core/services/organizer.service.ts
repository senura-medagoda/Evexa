import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import {
  AddSectionRequest,
  EventDetail,
  EventRequest,
  EventStatus,
  EventSummary,
  PageResponse,
  Section,
  TicketCategory,
  TicketCategoryRequest,
  UpdateTicketCategoryRequest,
  VenueDetail,
  VenueRequest,
  VenueSummary,
} from '../models/api.models';

/** Everything an organizer can do: their own venues, events and ticket categories. */
@Injectable({ providedIn: 'root' })
export class OrganizerService {
  private readonly http = inject(HttpClient);

  // ----- events -----
  events(status: EventStatus | '', page: number, size: number): Observable<PageResponse<EventSummary>> {
    let params = new HttpParams().set('page', page).set('size', size);
    if (status !== '') {
      params = params.set('status', status);
    }
    return this.http.get<PageResponse<EventSummary>>('/api/v1/organizer/events', { params });
  }

  event(id: number): Observable<EventDetail> {
    return this.http.get<EventDetail>(`/api/v1/organizer/events/${id}`);
  }

  createEvent(request: EventRequest): Observable<EventDetail> {
    return this.http.post<EventDetail>('/api/v1/organizer/events', request);
  }

  updateEvent(id: number, request: EventRequest): Observable<EventDetail> {
    return this.http.put<EventDetail>(`/api/v1/organizer/events/${id}`, request);
  }

  publish(id: number): Observable<EventDetail> {
    return this.http.post<EventDetail>(`/api/v1/organizer/events/${id}/publish`, {});
  }

  unpublish(id: number): Observable<EventDetail> {
    return this.http.post<EventDetail>(`/api/v1/organizer/events/${id}/unpublish`, {});
  }

  cancelEvent(id: number): Observable<EventDetail> {
    return this.http.post<EventDetail>(`/api/v1/organizer/events/${id}/cancel`, {});
  }

  addCategory(eventId: number, request: TicketCategoryRequest): Observable<TicketCategory> {
    return this.http.post<TicketCategory>(`/api/v1/organizer/events/${eventId}/categories`, request);
  }

  updateCategory(
    eventId: number,
    categoryId: number,
    request: UpdateTicketCategoryRequest,
  ): Observable<TicketCategory> {
    return this.http.put<TicketCategory>(
      `/api/v1/organizer/events/${eventId}/categories/${categoryId}`,
      request,
    );
  }

  deleteCategory(eventId: number, categoryId: number): Observable<void> {
    return this.http.delete<void>(`/api/v1/organizer/events/${eventId}/categories/${categoryId}`);
  }

  // ----- venues -----
  venues(page: number, size: number): Observable<PageResponse<VenueSummary>> {
    const params = new HttpParams().set('page', page).set('size', size);
    return this.http.get<PageResponse<VenueSummary>>('/api/v1/organizer/venues', { params });
  }

  venue(id: number): Observable<VenueDetail> {
    return this.http.get<VenueDetail>(`/api/v1/organizer/venues/${id}`);
  }

  createVenue(request: VenueRequest): Observable<VenueSummary> {
    return this.http.post<VenueSummary>('/api/v1/organizer/venues', request);
  }

  updateVenue(id: number, request: VenueRequest): Observable<VenueSummary> {
    return this.http.put<VenueSummary>(`/api/v1/organizer/venues/${id}`, request);
  }

  addSection(venueId: number, request: AddSectionRequest): Observable<Section> {
    return this.http.post<Section>(`/api/v1/organizer/venues/${venueId}/sections`, request);
  }

  deleteVenue(id: number): Observable<void> {
    return this.http.delete<void>(`/api/v1/organizer/venues/${id}`);
  }
}
