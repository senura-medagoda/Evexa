import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import {
  CreateUserRequest,
  PageResponse,
  UpdateUserRequest,
  User,
  UserSearchParams,
  UserStatus,
} from '../models/api.models';

@Injectable({ providedIn: 'root' })
export class AdminUserService {
  private readonly http = inject(HttpClient);

  list(params: UserSearchParams): Observable<PageResponse<User>> {
    let httpParams = new HttpParams().set('page', params.page).set('size', params.size);
    if (params.q.trim() !== '') {
      httpParams = httpParams.set('q', params.q.trim());
    }
    if (params.status !== '') {
      httpParams = httpParams.set('status', params.status);
    }
    if (params.role !== '') {
      httpParams = httpParams.set('role', params.role);
    }
    return this.http.get<PageResponse<User>>('/api/v1/admin/users', { params: httpParams });
  }

  get(id: number): Observable<User> {
    return this.http.get<User>(`/api/v1/admin/users/${id}`);
  }

  create(request: CreateUserRequest): Observable<User> {
    return this.http.post<User>('/api/v1/admin/users', request);
  }

  update(id: number, request: UpdateUserRequest): Observable<User> {
    return this.http.put<User>(`/api/v1/admin/users/${id}`, request);
  }

  updateStatus(id: number, status: UserStatus): Observable<User> {
    return this.http.patch<User>(`/api/v1/admin/users/${id}/status`, { status });
  }

  delete(id: number): Observable<void> {
    return this.http.delete<void>(`/api/v1/admin/users/${id}`);
  }
}
