import { Injectable, NgZone, inject } from '@angular/core';
import { MatDialog, MatDialogRef } from '@angular/material/dialog';
import { Router } from '@angular/router';
import { SessionWarningData, SessionWarningDialogComponent } from '../shared/session-warning-dialog.component';
import { ApiService } from './api.service';
import { NotificationService } from './notification.service';

export const TOKEN_KEY = 'employee-management-token';
const USERNAME_KEY = 'employee-management-username';
export const REMEMBERED_USER_KEY = 'employee-management-remembered-user';

/** UC-LOGIN-04: sign out after 30 minutes without user activity. */
export const IDLE_TIMEOUT_MS = 30 * 60 * 1000;
/** How long before the idle sign-out the warning dialog appears. */
export const IDLE_WARNING_MS = 60 * 1000;
/** Refresh the JWT when an active user's token has less than this left. */
const REFRESH_WINDOW_MS = 10 * 60 * 1000;

export type Role = 'ADMIN' | 'USER' | '';
export type LogoutReason = 'manual' | 'idle' | 'expired';

interface TokenPayload {
  sub?: string;
  role?: string;
  exp?: number;
}

export function decodeToken(token: string | null): TokenPayload | null {
  if (!token) return null;
  try {
    const payload = token.split('.')[1].replace(/-/g, '+').replace(/_/g, '/');
    return JSON.parse(atob(payload)) as TokenPayload;
  } catch {
    return null;
  }
}

@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly api = inject(ApiService);
  private readonly router = inject(Router);
  private readonly dialog = inject(MatDialog);
  private readonly notify = inject(NotificationService);
  private readonly zone = inject(NgZone);

  private idleTimer?: ReturnType<typeof setTimeout>;
  private warningTimer?: ReturnType<typeof setTimeout>;
  private warningRef?: MatDialogRef<SessionWarningDialogComponent, boolean>;
  private refreshInFlight?: Promise<void>;

  constructor() {
    if (typeof document !== 'undefined') {
      // Activity listeners run outside Angular so mouse movement doesn't trigger change detection.
      this.zone.runOutsideAngular(() => {
        for (const eventName of ['click', 'keydown', 'mousemove', 'touchstart', 'scroll']) {
          document.addEventListener(eventName, () => this.onActivity(), { passive: true });
        }
      });
    }
    if (this.isAuthenticated) this.resetIdleTimers();
  }

  get token(): string | null {
    return localStorage.getItem(TOKEN_KEY);
  }

  /** Token expiry in epoch milliseconds, or null when absent/unreadable. */
  get tokenExpiresAt(): number | null {
    const exp = decodeToken(this.token)?.exp;
    return typeof exp === 'number' ? exp * 1000 : null;
  }

  /** True only when a token exists and has not expired. */
  get isAuthenticated(): boolean {
    const expiresAt = this.tokenExpiresAt;
    return expiresAt !== null && expiresAt > Date.now();
  }

  get username(): string {
    return localStorage.getItem(USERNAME_KEY) ?? '';
  }

  get role(): Role {
    const role = decodeToken(this.token)?.role;
    return role === 'ADMIN' || role === 'USER' ? role : '';
  }

  get isAdmin(): boolean {
    return this.role === 'ADMIN';
  }

  async login(username: string, password: string, remember = false): Promise<void> {
    const response = await this.api.login(username, password);
    localStorage.setItem(TOKEN_KEY, response.token);
    localStorage.setItem(USERNAME_KEY, username);
    if (remember) localStorage.setItem(REMEMBERED_USER_KEY, username);
    else localStorage.removeItem(REMEMBERED_USER_KEY);
    this.resetIdleTimers();
  }

  /** Exchanges the current (still valid) token for a fresh one. Concurrent calls share one request. */
  refresh(): Promise<void> {
    this.refreshInFlight ??= this.api.refreshToken()
      .then((response) => localStorage.setItem(TOKEN_KEY, response.token))
      .catch(() => undefined) // A failed refresh is not fatal; a 401 later triggers sign-out.
      .finally(() => (this.refreshInFlight = undefined));
    return this.refreshInFlight;
  }

  /** Removes the stored session without navigating (used by guards). */
  clearSession(): void {
    this.clearTimers();
    this.warningRef?.close();
    this.warningRef = undefined;
    localStorage.removeItem(TOKEN_KEY);
    localStorage.removeItem(USERNAME_KEY);
  }

  logout(reason: LogoutReason = 'manual'): void {
    const hadSession = !!this.token;
    this.clearSession();
    void this.router.navigate(['/login']);
    if (!hadSession) return;
    if (reason === 'idle') this.notify.info('You were signed out after 30 minutes of inactivity.');
    if (reason === 'expired') this.notify.info('Your session has expired. Please sign in again.');
  }

  private onActivity(): void {
    // While the warning is open only its buttons count, so a stray mouse move can't dismiss it.
    if (!this.isAuthenticated || this.warningRef) return;
    this.resetIdleTimers();
    const expiresAt = this.tokenExpiresAt;
    if (expiresAt !== null && expiresAt - Date.now() < REFRESH_WINDOW_MS) void this.refresh();
  }

  private resetIdleTimers(): void {
    this.clearTimers();
    this.zone.runOutsideAngular(() => {
      this.warningTimer = setTimeout(() => this.zone.run(() => this.showIdleWarning()), IDLE_TIMEOUT_MS - IDLE_WARNING_MS);
      this.idleTimer = setTimeout(() => this.zone.run(() => this.logout('idle')), IDLE_TIMEOUT_MS);
    });
  }

  private showIdleWarning(): void {
    if (!this.isAuthenticated || this.warningRef) return;
    this.warningRef = this.dialog.open<SessionWarningDialogComponent, SessionWarningData, boolean>(
      SessionWarningDialogComponent,
      { data: { seconds: IDLE_WARNING_MS / 1000 }, disableClose: true, width: '420px' }
    );
    this.warningRef.afterClosed().subscribe((stay) => {
      this.warningRef = undefined;
      if (stay === true) {
        this.resetIdleTimers();
        void this.refresh();
      } else if (stay === false) {
        this.logout();
      } // undefined: closed by the idle sign-out itself.
    });
  }

  private clearTimers(): void {
    clearTimeout(this.idleTimer);
    clearTimeout(this.warningTimer);
  }
}
