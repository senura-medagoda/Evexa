import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import {
  EventDetail,
  EventSearchParams,
  EventSeat,
  EventSummary,
  PageResponse,
} from '../models/api.models';

@Injectable({ providedIn: 'root' })
export class EventService {
  private readonly http = inject(HttpClient);

  search(params: EventSearchParams): Observable<PageResponse<EventSummary>> {
    let httpParams = new HttpParams().set('page', params.page).set('size', params.size);
    if (params.q.trim() !== '') {
      httpParams = httpParams.set('q', params.q.trim());
    }
    if (params.category !== '') {
      httpParams = httpParams.set('category', params.category);
    }
    if (params.city.trim() !== '') {
      httpParams = httpParams.set('city', params.city.trim());
    }
    return this.http.get<PageResponse<EventSummary>>('/api/v1/events', { params: httpParams });
  }

  get(id: number): Observable<EventDetail> {
    return this.http.get<EventDetail>(`/api/v1/events/${id}`);
  }

  seats(eventId: number): Observable<EventSeat[]> {
    return this.http.get<EventSeat[]>(`/api/v1/events/${eventId}/seats`);
  }
}
