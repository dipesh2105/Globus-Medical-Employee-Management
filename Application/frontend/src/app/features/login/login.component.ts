import { Component, OnDestroy, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatCheckboxModule } from '@angular/material/checkbox';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { Router } from '@angular/router';
import { ApiService } from '../../core/api.service';
import { AuthService, REMEMBERED_USER_KEY } from '../../core/auth.service';
import { apiErrorMessage } from '../../core/errors';

/** How long the server may stay asleep before we stop retrying (free hosting cold start is ~1 min). */
const WAKE_TIMEOUT_MS = 3 * 60 * 1000;

@Component({
  selector: 'app-login',
  standalone: true,
  imports: [ReactiveFormsModule, MatButtonModule, MatCheckboxModule, MatFormFieldModule, MatInputModule],
  templateUrl: './login.component.html',
  styleUrl: './login.component.scss'
})
export class LoginComponent implements OnDestroy {
  private readonly auth = inject(AuthService);
  private readonly api = inject(ApiService);
  private readonly router = inject(Router);
  private readonly formBuilder = inject(FormBuilder);
  readonly loginForm = this.formBuilder.nonNullable.group({
    username: ['', [Validators.required, Validators.minLength(3)]],
    password: ['', [Validators.required, Validators.minLength(6)]],
    remember: [false]
  });
  error = '';
  busy = false;
  showPassword = false;
  /** 'checking' -> 'ready', or -> 'waking' while a sleeping free-tier server starts, or -> 'unreachable'. */
  readonly serverStatus = signal<'checking' | 'waking' | 'ready' | 'unreachable'>('checking');
  private destroyed = false;

  constructor() {
    const remembered = localStorage.getItem(REMEMBERED_USER_KEY);
    if (remembered) this.loginForm.patchValue({ username: remembered, remember: true });
    void this.wakeServer();
  }

  ngOnDestroy(): void {
    this.destroyed = true;
  }

  /** Pings the API so a sleeping server starts while the user types their credentials. */
  private async wakeServer(): Promise<void> {
    const deadline = Date.now() + WAKE_TIMEOUT_MS;
    while (!this.destroyed && Date.now() < deadline) {
      try {
        await this.api.health(this.serverStatus() === 'checking' ? 4000 : 25000);
        this.serverStatus.set('ready');
        return;
      } catch {
        this.serverStatus.set('waking');
        await new Promise((resolve) => setTimeout(resolve, 3000));
      }
    }
    if (!this.destroyed) this.serverStatus.set('unreachable');
  }

  async signIn(): Promise<void> {
    if (this.loginForm.invalid) {
      this.loginForm.markAllAsTouched();
      return;
    }
    this.error = '';
    this.busy = true;
    const value = this.loginForm.getRawValue();
    try {
      await this.auth.login(value.username.trim(), value.password, value.remember);
      await this.router.navigate(['/employees']);
    } catch (error: unknown) {
      this.error = apiErrorMessage(error, 'Sign-in failed. Check your credentials and try again.');
    } finally {
      this.busy = false;
    }
  }
}
