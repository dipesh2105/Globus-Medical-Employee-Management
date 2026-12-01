import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideNoopAnimations } from '@angular/platform-browser/animations';
import { Router, UrlTree, provideRouter } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { adminGuard, authGuard } from './auth.guard';
import { authInterceptor } from './auth.interceptor';
import { AuthService, IDLE_TIMEOUT_MS, LAST_ACTIVITY_KEY, TOKEN_KEY } from './auth.service';

/** Builds an unsigned JWT-shaped string; the client only reads the payload. */
function fakeToken(payload: { role?: string; exp?: number }): string {
  const encode = (value: object) => btoa(JSON.stringify(value)).replace(/=+$/, '').replace(/\+/g, '-').replace(/\//g, '_');
  return `${encode({ alg: 'HS256' })}.${encode({ sub: 'av.chen', ...payload })}.signature`;
}

const inOneHour = () => Math.floor(Date.now() / 1000) + 3600;
const anHourAgo = () => Math.floor(Date.now() / 1000) - 3600;

describe('authentication', () => {
  let auth: AuthService;
  let router: Router;

  beforeEach(() => {
    localStorage.clear();
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        provideHttpClient(withInterceptors([authInterceptor])),
        provideHttpClientTesting(),
        provideNoopAnimations()
      ]
    });
    auth = TestBed.inject(AuthService);
    router = TestBed.inject(Router);
    spyOn(router, 'navigate').and.resolveTo(true);
  });

  afterEach(() => localStorage.clear());

  const runGuard = (guard: typeof authGuard | typeof adminGuard) =>
    TestBed.runInInjectionContext(() => (guard as () => boolean | UrlTree)());

  describe('AuthService', () => {
    it('treats a missing or expired token as signed out', () => {
      expect(auth.isAuthenticated).toBeFalse();
      localStorage.setItem(TOKEN_KEY, fakeToken({ exp: anHourAgo() }));
      expect(auth.isAuthenticated).toBeFalse();
    });

    it('does not sign out for idleness while another tab is in use', () => {
      localStorage.setItem(TOKEN_KEY, fakeToken({ role: 'ADMIN', exp: inOneHour() }));
      localStorage.setItem(LAST_ACTIVITY_KEY, String(Date.now() - 1000));
      (auth as unknown as { onIdleTimeout(): void }).onIdleTimeout();
      expect(auth.token).not.toBeNull();
      expect(router.navigate).not.toHaveBeenCalled();
    });

    it('signs out once every tab has been idle for the timeout', () => {
      localStorage.setItem(TOKEN_KEY, fakeToken({ role: 'ADMIN', exp: inOneHour() }));
      localStorage.setItem(LAST_ACTIVITY_KEY, String(Date.now() - IDLE_TIMEOUT_MS - 1000));
      (auth as unknown as { onIdleTimeout(): void }).onIdleTimeout();
      expect(auth.token).toBeNull();
      expect(router.navigate).toHaveBeenCalledWith(['/login']);
    });

    it('follows a sign-out made in another tab', () => {
      window.dispatchEvent(new StorageEvent('storage', { key: TOKEN_KEY, oldValue: 'x', newValue: null }));
      expect(router.navigate).toHaveBeenCalledWith(['/login']);
    });

    it('reads the role claim from a valid token', () => {
      localStorage.setItem(TOKEN_KEY, fakeToken({ role: 'ADMIN', exp: inOneHour() }));
      expect(auth.isAuthenticated).toBeTrue();
      expect(auth.isAdmin).toBeTrue();
    });
  });

  describe('authGuard', () => {
    it('allows a valid token', () => {
      localStorage.setItem(TOKEN_KEY, fakeToken({ role: 'USER', exp: inOneHour() }));
      expect(runGuard(authGuard)).toBeTrue();
    });

    it('redirects to /login and clears an expired token', () => {
      localStorage.setItem(TOKEN_KEY, fakeToken({ role: 'ADMIN', exp: anHourAgo() }));
      const result = runGuard(authGuard);
      expect(result instanceof UrlTree && router.serializeUrl(result)).toBe('/login');
      expect(localStorage.getItem(TOKEN_KEY)).toBeNull();
    });
  });

  describe('adminGuard', () => {
    it('sends non-admin users back to the employee directory', () => {
      localStorage.setItem(TOKEN_KEY, fakeToken({ role: 'USER', exp: inOneHour() }));
      const result = runGuard(adminGuard);
      expect(result instanceof UrlTree && router.serializeUrl(result)).toBe('/employees');
    });
  });

  describe('authInterceptor', () => {
    it('attaches the bearer token to API calls', async () => {
      const token = fakeToken({ role: 'ADMIN', exp: inOneHour() });
      localStorage.setItem(TOKEN_KEY, token);
      const http = TestBed.inject(HttpClient);
      const controller = TestBed.inject(HttpTestingController);

      const response = firstValueFrom(http.get('/api/employees'));
      const request = controller.expectOne('/api/employees');
      expect(request.request.headers.get('Authorization')).toBe(`Bearer ${token}`);
      request.flush({});
      await response;
    });

    it('signs out and redirects to /login when the API answers 401', async () => {
      localStorage.setItem(TOKEN_KEY, fakeToken({ role: 'ADMIN', exp: inOneHour() }));
      const http = TestBed.inject(HttpClient);
      const controller = TestBed.inject(HttpTestingController);

      const response = firstValueFrom(http.get('/api/employees')).catch((error: unknown) => error);
      controller.expectOne('/api/employees').flush({}, { status: 401, statusText: 'Unauthorized' });
      await response;

      expect(localStorage.getItem(TOKEN_KEY)).toBeNull();
      expect(router.navigate).toHaveBeenCalledWith(['/login']);
    });

    it('also redirects on 401 when the token was already removed by another tab', async () => {
      const http = TestBed.inject(HttpClient);
      const controller = TestBed.inject(HttpTestingController);

      const response = firstValueFrom(http.get('/api/employees')).catch((error: unknown) => error);
      controller.expectOne('/api/employees').flush({}, { status: 401, statusText: 'Unauthorized' });
      await response;

      expect(router.navigate).toHaveBeenCalledWith(['/login']);
    });
  });
});
