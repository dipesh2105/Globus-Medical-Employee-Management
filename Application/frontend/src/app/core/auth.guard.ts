import { inject } from '@angular/core';
import { CanActivateChildFn, CanActivateFn, Router } from '@angular/router';
import { AuthService } from './auth.service';

/** UC-LOGOUT-02: every route except /login needs a present, unexpired token. */
export const authGuard: CanActivateChildFn = () => {
  const auth = inject(AuthService);
  if (auth.isAuthenticated) return true;
  if (auth.token) auth.clearSession(); // Expired token: drop it so the login page starts clean.
  return inject(Router).createUrlTree(['/login']);
};

/** Admin-only screens (Reports). Other roles are sent back to the directory. */
export const adminGuard: CanActivateFn = () =>
  inject(AuthService).isAdmin || inject(Router).createUrlTree(['/employees']);

/** Keeps signed-in users off the login page. */
export const loginGuard: CanActivateFn = () =>
  !inject(AuthService).isAuthenticated || inject(Router).createUrlTree(['/employees']);
