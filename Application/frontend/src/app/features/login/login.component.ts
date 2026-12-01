import { Component, inject } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatCheckboxModule } from '@angular/material/checkbox';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { Router } from '@angular/router';
import { AuthService, REMEMBERED_USER_KEY } from '../../core/auth.service';
import { apiError } from '../../core/errors';

@Component({
  selector: 'app-login',
  standalone: true,
  imports: [ReactiveFormsModule, MatButtonModule, MatCheckboxModule, MatFormFieldModule, MatInputModule],
  templateUrl: './login.component.html',
  styleUrl: './login.component.scss'
})
export class LoginComponent {
  private readonly auth = inject(AuthService);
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

  constructor() {
    const remembered = localStorage.getItem(REMEMBERED_USER_KEY);
    if (remembered) this.loginForm.patchValue({ username: remembered, remember: true });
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
      this.error = errorMessage(error, 'Sign-in failed. Check your credentials and try again.');
    } finally {
      this.busy = false;
    }
  }
}

function errorMessage(error: unknown, fallback: string): string {
  const { status, message } = apiError(error);
  if (status === 0) return 'Cannot reach the server. Check your connection and try again.';
  return message ?? fallback;
}
