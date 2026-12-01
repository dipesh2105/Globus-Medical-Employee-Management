import { DestroyRef } from '@angular/core';
import { fakeAsync, tick } from '@angular/core/testing';
import { presetRange, toIsoDate } from '../features/reports/reports.component';
import { liveRefresh } from './live-refresh';

class FakeDestroyRef implements DestroyRef {
  destroyed = false;
  private readonly callbacks: (() => void)[] = [];
  onDestroy(callback: () => void): () => void {
    this.callbacks.push(callback);
    return () => undefined;
  }
  destroy(): void {
    this.destroyed = true;
    this.callbacks.forEach((callback) => callback());
  }
}

describe('liveRefresh', () => {
  it('refreshes on every interval until the page is destroyed', fakeAsync(() => {
    const destroyRef = new FakeDestroyRef();
    let calls = 0;
    liveRefresh(destroyRef, () => calls++, 1_000);

    tick(3_000);
    expect(calls).toBe(3);

    destroyRef.destroy();
    tick(3_000);
    expect(calls).toBe(3);
  }));

  it('refreshes straight away when the user returns to the tab', fakeAsync(() => {
    const destroyRef = new FakeDestroyRef();
    let calls = 0;
    liveRefresh(destroyRef, () => calls++, 60_000);

    document.dispatchEvent(new Event('visibilitychange'));
    expect(calls).toBe(1);
    destroyRef.destroy();
  }));
});

describe('presetRange', () => {
  const today = new Date(2026, 11, 1, 18, 30);
  const iso = (range: { fromDate: Date | null; toDate: Date | null }) => [toIsoDate(range.fromDate), toIsoDate(range.toDate)];

  it('covers this month, this year, and all time', () => {
    expect(iso(presetRange('month', today))).toEqual(['2026-12-01', '2026-12-01']);
    expect(iso(presetRange('year', today))).toEqual(['2026-01-01', '2026-12-01']);
    expect(iso(presetRange('all', today))).toEqual(['', '']);
  });
});
