import { HttpErrorResponse } from '@angular/common/http';
import { ProblemDetail } from '../models/api.models';

export interface ApiErrorInfo {
  message: string;
  fieldErrors: Record<string, string>;
}

/** Turns anything thrown by HttpClient into a message that is safe to show to a user. */
export function toApiError(error: unknown): ApiErrorInfo {
  if (error instanceof HttpErrorResponse) {
    if (error.status === 0) {
      return { message: 'Cannot reach the server. Is the backend running?', fieldErrors: {} };
    }
    const body =
      typeof error.error === 'object' && error.error !== null ? (error.error as ProblemDetail) : null;
    return {
      message: body?.detail ?? body?.title ?? `The request failed (${error.status}).`,
      fieldErrors: body?.errors ?? {},
    };
  }
  return { message: 'Something went wrong. Please try again.', fieldErrors: {} };
}
