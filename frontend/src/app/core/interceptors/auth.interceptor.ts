import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { catchError, throwError } from 'rxjs';
import { AuthService } from '../services/auth.service';

/**
 * Runs for every HTTP call: adds "Authorization: Bearer <token>" to our API calls, and
 * logs the user out when the server says the token is no longer valid.
 */
export const authInterceptor: HttpInterceptorFn = (request, next) => {
  const auth = inject(AuthService);
  const token = auth.token();

  const isApiCall = request.url.startsWith('/api/');
  const isAuthCall = request.url.startsWith('/api/v1/auth/'); // login and register never need a token

  const outgoing =
    token !== null && isApiCall && !isAuthCall
      ? request.clone({ setHeaders: { Authorization: `Bearer ${token}` } })
      : request;

  return next(outgoing).pipe(
    catchError((error: unknown) => {
      if (error instanceof HttpErrorResponse && error.status === 401 && token !== null && !isAuthCall) {
        auth.logout();
      }
      return throwError(() => error);
    }),
  );
};
