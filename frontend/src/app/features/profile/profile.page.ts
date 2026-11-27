import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import {
  AbstractControl,
  FormGroup,
  NonNullableFormBuilder,
  ReactiveFormsModule,
  ValidationErrors,
  Validators,
} from '@angular/forms';
import { Router } from '@angular/router';

import { API_BASE_URL } from '../../core/api-config';
import { CurrentUser, ROLE_LABELS } from '../../core/auth/auth.models';
import { AuthService } from '../../core/auth/auth.service';
import { toApiError } from '../../core/http/api-error';
import { initialsOf } from '../../core/layout/admin-layout';
import { ToastService } from '../../shared/ui/toast';

function passwordsMatch(group: AbstractControl): ValidationErrors | null {
  return group.get('newPassword')?.value === group.get('confirmPassword')?.value ? null : { passwordMismatch: true };
}

@Component({
  selector: 'app-profile-page',
  imports: [ReactiveFormsModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './profile.page.html',
})
export class ProfilePage {
  private readonly http = inject(HttpClient);
  private readonly base = inject(API_BASE_URL);
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  private readonly toast = inject(ToastService);
  private readonly fb = inject(NonNullableFormBuilder);

  protected readonly user = this.auth.user;
  protected readonly initials = computed(() => initialsOf(this.user()?.fullName ?? ''));
  protected readonly roleLabel = computed(() => {
    const u = this.user();
    return u ? ROLE_LABELS[u.role] : '';
  });

  protected readonly infoForm = this.fb.group({
    fullName: [this.user()?.fullName ?? '', [Validators.required, Validators.maxLength(100)]],
    email: [this.user()?.email ?? '', [Validators.required, Validators.email, Validators.maxLength(254)]],
  });
  protected readonly savingInfo = signal(false);
  protected readonly infoError = signal<string | null>(null);

  protected readonly passwordForm = this.fb.group(
    {
      currentPassword: ['', [Validators.required]],
      newPassword: ['', [Validators.required, Validators.minLength(8), Validators.maxLength(72)]],
      confirmPassword: ['', [Validators.required]],
    },
    { validators: passwordsMatch },
  );
  protected readonly savingPassword = signal(false);
  protected readonly passwordError = signal<string | null>(null);

  protected saveInfo(): void {
    if (this.infoForm.invalid || this.savingInfo()) {
      this.infoForm.markAllAsTouched();
      return;
    }
    this.savingInfo.set(true);
    this.infoError.set(null);
    this.http.patch<CurrentUser>(`${this.base}/users/me`, this.infoForm.getRawValue()).subscribe({
      next: (user) => {
        this.auth.setCurrentUser(user);
        this.infoForm.markAsPristine();
        this.savingInfo.set(false);
        this.toast.success('Đã cập nhật hồ sơ.');
      },
      error: (err: HttpErrorResponse) => {
        this.infoError.set(toApiError(err).detail);
        this.savingInfo.set(false);
      },
    });
  }

  protected changePassword(): void {
    if (this.passwordForm.invalid || this.savingPassword()) {
      this.passwordForm.markAllAsTouched();
      return;
    }
    this.savingPassword.set(true);
    this.passwordError.set(null);
    const { currentPassword, newPassword } = this.passwordForm.getRawValue();
    this.http.post<void>(`${this.base}/users/me/password`, { currentPassword, newPassword }).subscribe({
      next: () => {
        // All sessions were revoked server-side: sign out locally and ask for a fresh login.
        this.auth.clearSession();
        this.toast.success('Đã đổi mật khẩu. Vui lòng đăng nhập lại.');
        void this.router.navigate(['/login']);
      },
      error: (err: HttpErrorResponse) => {
        this.passwordError.set(toApiError(err).detail);
        this.savingPassword.set(false);
      },
    });
  }

  protected invalid(form: 'info' | 'password', name: string): boolean {
    const group: FormGroup = form === 'info' ? this.infoForm : this.passwordForm;
    const control = group.get(name);
    return !!control && control.touched && control.invalid;
  }
}
