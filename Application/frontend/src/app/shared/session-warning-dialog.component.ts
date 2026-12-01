import { Component, OnDestroy, inject, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialogModule } from '@angular/material/dialog';

export interface SessionWarningData {
  seconds: number;
}

/** Shown shortly before the idle timeout. Closes with true (stay) or false (sign out). */
@Component({
  selector: 'app-session-warning-dialog',
  standalone: true,
  imports: [MatDialogModule, MatButtonModule],
  template: `
    <h2 mat-dialog-title>Are you still there?</h2>
    <mat-dialog-content>
      <p class="dialog-message" role="alert">
        You've been inactive for a while. For your security you'll be signed out in
        <strong>{{ remaining() }}</strong> {{ remaining() === 1 ? 'second' : 'seconds' }}.
      </p>
    </mat-dialog-content>
    <mat-dialog-actions align="end">
      <button mat-button type="button" [mat-dialog-close]="false">Sign out</button>
      <button mat-flat-button type="button" cdkFocusInitial [mat-dialog-close]="true">Stay signed in</button>
    </mat-dialog-actions>
  `
})
export class SessionWarningDialogComponent implements OnDestroy {
  private readonly data = inject<SessionWarningData>(MAT_DIALOG_DATA);
  readonly remaining = signal(this.data.seconds);
  private readonly countdown = setInterval(() => this.remaining.update((value) => Math.max(0, value - 1)), 1000);

  ngOnDestroy(): void {
    clearInterval(this.countdown);
  }
}
