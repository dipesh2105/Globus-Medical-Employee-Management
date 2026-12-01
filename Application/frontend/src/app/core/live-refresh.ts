import { DestroyRef } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { filter, fromEvent, interval, merge } from 'rxjs';

/** How often an open page re-reads its data from the API. */
export const LIVE_REFRESH_MS = 15_000;

/**
 * Keeps a page in step with the database: calls `refresh` every `everyMs` while the browser tab
 * is visible, and straight away when the user returns to the tab. Polling (rather than server
 * push) also picks up changes made outside the app, such as rows edited directly in MySQL.
 * Stops automatically when the component is destroyed.
 */
export function liveRefresh(destroyRef: DestroyRef, refresh: () => void, everyMs = LIVE_REFRESH_MS): void {
  const visible = () => document.visibilityState === 'visible';
  merge(
    interval(everyMs).pipe(filter(visible)),
    fromEvent(document, 'visibilitychange').pipe(filter(visible))
  ).pipe(takeUntilDestroyed(destroyRef)).subscribe(() => refresh());
}
