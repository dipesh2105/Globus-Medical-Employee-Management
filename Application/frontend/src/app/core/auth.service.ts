import { Injectable, NgZone, inject } from '@angular/core';
import { MatDialog, MatDialogRef } from '@angular/material/dialog';
import { Router } from '@angular/router';
import { SessionWarningData, SessionWarningDialogComponent } from '../shared/session-warning-dialog.component';
import { ApiService } from './api.service';
import { NotificationService } from './notification.service';

export const TOKEN_KEY = 'employee-management-token';
const USERNAME_KEY = 'employee-management-username';
export const REMEMBERED_USER_KEY = 'employee-management-remembered-user';
/** Last user activity in any tab (epoch ms), so one idle tab doesn't sign out a tab in use. */
export const LAST_ACTIVITY_KEY = 'employee-management-last-activity';
/** Write the shared activity time at most this often. */
const ACTIVITY_WRITE_INTERVAL_MS = 5000;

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
  private lastActivityWrite = 0;

  constructor() {
    if (typeof document !== 'undefined') {
      // Activity listeners run outside Angular so mouse movement doesn't trigger change detection.
      this.zone.runOutsideAngular(() => {
        for (const eventName of ['click', 'keydown', 'mousemove', 'touchstart', 'scroll']) {
          document.addEventListener(eventName, () => this.onActivity(), { passive: true });
        }
        window.addEventListener('storage', (event) => this.onOtherTabChange(event));
      });
    }
    if (this.isAuthenticated) {
      // Sessions started before activity was shared have no timestamp yet.
      if (!localStorage.getItem(LAST_ACTIVITY_KEY)) this.recordActivity(true);
      this.resetIdleTimers();
    }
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
    this.recordActivity(true);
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
    localStorage.removeItem(LAST_ACTIVITY_KEY);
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
    this.recordActivity();
    this.resetIdleTimers();
    const expiresAt = this.tokenExpiresAt;
    if (expiresAt !== null && expiresAt - Date.now() < REFRESH_WINDOW_MS) void this.refresh();
  }

  /** Shares this tab's activity with the other tabs (throttled, unless `force`). */
  private recordActivity(force = false): void {
    const now = Date.now();
    if (!force && now - this.lastActivityWrite < ACTIVITY_WRITE_INTERVAL_MS) return;
    this.lastActivityWrite = now;
    localStorage.setItem(LAST_ACTIVITY_KEY, String(now));
  }

  /** Milliseconds since the last activity in any tab. */
  private idleFor(): number {
    const last = Number(localStorage.getItem(LAST_ACTIVITY_KEY));
    return Number.isFinite(last) && last > 0 ? Date.now() - last : IDLE_TIMEOUT_MS;
  }

  /** Schedules the warning and sign-out relative to the last activity in any tab. */
  private resetIdleTimers(): void {
    this.clearTimers();
    const remaining = Math.max(0, IDLE_TIMEOUT_MS - this.idleFor());
    this.zone.runOutsideAngular(() => {
      this.warningTimer = setTimeout(() => this.zone.run(() => this.showIdleWarning()), Math.max(0, remaining - IDLE_WARNING_MS));
      this.idleTimer = setTimeout(() => this.zone.run(() => this.onIdleTimeout()), remaining);
    });
  }

  private onIdleTimeout(): void {
    // Another tab may have been used since this timer was set.
    if (this.idleFor() < IDLE_TIMEOUT_MS) {
      this.resetIdleTimers();
      return;
    }
    this.logout('idle');
  }

  /** Keeps tabs in step: sign-out and activity in one tab apply to all of them. */
  private onOtherTabChange(event: StorageEvent): void {
    if (event.key === TOKEN_KEY && !event.newValue) {
      this.zone.run(() => {
        this.clearTimers();
        this.warningRef?.close();
        this.warningRef = undefined;
        void this.router.navigate(['/login']);
      });
    } else if (event.key === LAST_ACTIVITY_KEY && event.newValue && this.isAuthenticated) {
      this.zone.run(() => {
        this.warningRef?.close(true); // The user is active elsewhere: drop this tab's warning.
        this.resetIdleTimers();
      });
    }
  }

  private showIdleWarning(): void {
    if (!this.isAuthenticated || this.warningRef) return;
    if (this.idleFor() < IDLE_TIMEOUT_MS - IDLE_WARNING_MS) {
      this.resetIdleTimers(); // Active in another tab.
      return;
    }
    this.warningRef = this.dialog.open<SessionWarningDialogComponent, SessionWarningData, boolean>(
      SessionWarningDialogComponent,
      { data: { seconds: IDLE_WARNING_MS / 1000 }, disableClose: true, width: '420px' }
    );
    this.warningRef.afterClosed().subscribe((stay) => {
      this.warningRef = undefined;
      if (stay === true) {
        this.recordActivity(true);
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
