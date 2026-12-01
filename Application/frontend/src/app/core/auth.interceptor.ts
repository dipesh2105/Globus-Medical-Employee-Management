import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { catchError, throwError } from 'rxjs';
import { AuthService } from './auth.service';

/**
 * Attaches the JWT to API calls and signs the user out when the API rejects the token
 * (expired, tampered with, or the account was disabled).
 */
export const authInterceptor: HttpInterceptorFn = (request, next) => {
  const auth = inject(AuthService);
  const isApiCall = request.url.startsWith('/api/');
  const isLogin = request.url.endsWith('/api/auth/login');
  const token = auth.token;

  const outgoing = token && isApiCall && !isLogin
    ? request.clone({ setHeaders: { Authorization: `Bearer ${token}` } })
    : request;

  return next(outgoing).pipe(
    catchError((error: unknown) => {
      if (error instanceof HttpErrorResponse && error.status === 401 && isApiCall && !isLogin && token) {
        auth.logout('expired');
      }
      return throwError(() => error);
    })
  );
};
