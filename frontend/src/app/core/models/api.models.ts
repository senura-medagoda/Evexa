// These types mirror the JSON that the Spring Boot API sends and receives.

export type Role = 'CUSTOMER' | 'ORGANIZER' | 'STAFF' | 'ADMIN';
export type UserStatus = 'ACTIVE' | 'BLOCKED' | 'PENDING_APPROVAL' | 'DELETED';
export type AccountType = 'CUSTOMER' | 'ORGANIZER';
export type EventCategory = 'CONCERT' | 'MOVIE' | 'SPORTS' | 'CONFERENCE' | 'THEATRE' | 'OTHER';
export type EventStatus = 'DRAFT' | 'PUBLISHED' | 'CANCELLED';
export type BookingStatus = 'PENDING' | 'CONFIRMED' | 'CANCELLED' | 'EXPIRED';
export type SeatStatus = 'AVAILABLE' | 'HELD' | 'SOLD';
export type TicketStatus = 'ACTIVE' | 'USED' | 'CANCELLED';

export const BOOKING_STATUSES: readonly BookingStatus[] = ['PENDING', 'CONFIRMED', 'CANCELLED', 'EXPIRED'];

export const EVENT_CATEGORIES: readonly EventCategory[] = [
  'CONCERT',
  'MOVIE',
  'SPORTS',
  'CONFERENCE',
  'THEATRE',
  'OTHER',
];

export interface User {
  id: number;
  fullName: string;
  email: string;
  role: Role;
  status: UserStatus;
  createdAt: string; // ISO-8601 instant, e.g. "2026-11-27T08:40:29.289319Z"
}

export interface LoginRequest {
  email: string;
  password: string;
}

export interface RegisterRequest {
  fullName: string;
  email: string;
  password: string;
  accountType: AccountType;
}

export interface AuthResponse {
  accessToken: string;
  tokenType: string;
  expiresInSeconds: number;
  user: User;
}

export interface PageResponse<T> {
  content: T[];
  page: number; // zero-based
  size: number;
  totalElements: number;
  totalPages: number;
}

export interface VenueSummary {
  id: number;
  name: string;
  address: string;
  city: string;
}

export interface TicketCategory {
  id: number;
  name: string;
  price: number;
  sectionId: number;
  sectionName: string;
  capacity: number;
}

export interface EventSummary {
  id: number;
  title: string;
  category: EventCategory;
  status: EventStatus;
  startTime: string;
  endTime: string;
  posterUrl: string | null;
  venueName: string;
  city: string;
}

export interface EventDetail {
  id: number;
  title: string;
  description: string | null;
  category: EventCategory;
  status: EventStatus;
  startTime: string;
  endTime: string;
  posterUrl: string | null;
  venue: VenueSummary;
  organizerName: string;
  categories: TicketCategory[];
  createdAt: string;
}

export interface EventSearchParams {
  q: string;
  category: EventCategory | '';
  city: string;
  page: number;
  size: number;
}

// The error body of the API (RFC 9457 "problem details").
export interface ProblemDetail {
  title?: string;
  status?: number;
  detail?: string;
  errors?: Record<string, string>;
}

export interface EventSeat {
  id: number;
  sectionName: string;
  rowLabel: string;
  seatNumber: number;
  categoryName: string;
  price: number;
  status: SeatStatus;
}

export interface HoldSeatsRequest {
  eventId: number;
  seatIds: number[];
}

export interface BookingItem {
  id: number;
  eventSeatId: number;
  sectionName: string;
  rowLabel: string;
  seatNumber: number;
  categoryName: string;
  price: number;
}

export interface Booking {
  id: number;
  eventId: number;
  eventTitle: string;
  status: BookingStatus;
  totalAmount: number;
  currency: string;
  expiresAt: string | null;
  confirmedAt: string | null;
  items: BookingItem[];
  createdAt: string;
}

export interface BookingSummary {
  id: number;
  eventId: number;
  eventTitle: string;
  status: BookingStatus;
  totalAmount: number;
  expiresAt: string | null;
  createdAt: string;
}

export interface CheckoutRequest {
  phone: string;
  address: string;
  city: string;
}

/** Everything needed to POST the customer's browser to PayHere. */
export interface CheckoutResponse {
  actionUrl: string;
  method: string;
  orderId: string;
  amount: string;
  currency: string;
  holdExpiresAt: string;
  fields: Record<string, string>;
}

export interface Ticket {
  id: number;
  bookingId: number;
  eventId: number;
  eventTitle: string;
  eventStartTime: string;
  sectionName: string;
  rowLabel: string;
  seatNumber: number;
  categoryName: string;
  code: string;
  status: TicketStatus;
  usedAt: string | null;
}

export interface Section {
  id: number;
  name: string;
  rowCount: number;
  seatsPerRow: number;
  seatCount: number;
}

export interface VenueDetail {
  id: number;
  name: string;
  address: string;
  city: string;
  capacity: number;
  sections: Section[];
  createdAt: string;
}

export interface VenueRequest {
  name: string;
  address: string;
  city: string;
}

export interface AddSectionRequest {
  name: string;
  rows: number;
  seatsPerRow: number;
}

export interface EventRequest {
  title: string;
  description: string | null;
  category: EventCategory;
  venueId: number;
  startTime: string; // ISO instant
  endTime: string;
  posterUrl: string | null;
}

export interface TicketCategoryRequest {
  name: string;
  sectionId: number;
  price: number;
}

export interface UpdateTicketCategoryRequest {
  name: string;
  price: number;
}

// ---------- Admin ----------

export const ROLES: readonly Role[] = ['CUSTOMER', 'ORGANIZER', 'STAFF', 'ADMIN'];
export const USER_STATUSES: readonly UserStatus[] = ['ACTIVE', 'PENDING_APPROVAL', 'BLOCKED', 'DELETED'];

export interface UserSearchParams {
  q: string;
  status: UserStatus | '';
  role: Role | '';
  page: number;
  size: number;
}

export interface CreateUserRequest {
  fullName: string;
  email: string;
  password: string;
  role: Role;
  status?: UserStatus;
}

export interface UpdateUserRequest {
  fullName: string;
  email: string;
  role: Role;
  password?: string;
}

// ---------- Staff ----------

export interface CheckInRequest {
  eventId: number;
  code: string;
}

export interface CheckInResponse {
  ticketId: number;
  eventTitle: string;
  sectionName: string;
  rowLabel: string;
  seatNumber: number;
  categoryName: string;
  checkedInAt: string;
}
