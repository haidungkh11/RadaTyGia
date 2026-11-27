import { HttpErrorResponse } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, computed, effect, inject, input, output, signal } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';

import { ALL_ROLES, HEAD_OFFICE_ROLES, ROLE_LABELS, Role, UserSummary, requiresBranch } from '../../../core/auth/auth.models';
import { AuthService } from '../../../core/auth/auth.service';
import { toApiError } from '../../../core/http/api-error';
import { Modal } from '../../../shared/ui/modal';
import { AdminApiService, Branch } from '../admin-api.service';

const USERNAME_PATTERN = /^[A-Za-z0-9._-]{3,50}$/;

/** Create (user = null) or edit (user set) dialog. Mirrors backend DTO constraints. */
@Component({
  selector: 'app-user-editor-dialog',
  imports: [ReactiveFormsModule, Modal],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <app-modal [open]="open()" [title]="isEdit() ? 'Sửa người dùng' : 'Thêm người dùng'" (closed)="closed.emit()">
      <form [formGroup]="form" (ngSubmit)="submit()" id="user-editor-form" novalidate>
        @if (!isEdit()) {
          <div class="form-floating mb-2">
            <input id="ue-username" class="form-control" formControlName="username" placeholder="x"
              autocomplete="off" [class.is-invalid]="invalid('username')" />
            <label for="ue-username">Tên đăng nhập</label>
            <div class="invalid-feedback">{{ fieldError('username') ?? '3–50 ký tự: chữ, số, . _ -' }}</div>
          </div>
        }
        <div class="form-floating mb-2">
          <input id="ue-fullname" class="form-control" formControlName="fullName" placeholder="x"
            [class.is-invalid]="invalid('fullName')" />
          <label for="ue-fullname">Họ và tên</label>
          <div class="invalid-feedback">Vui lòng nhập họ tên (tối đa 100 ký tự).</div>
        </div>
        <div class="form-floating mb-2">
          <input id="ue-email" type="email" class="form-control" formControlName="email" placeholder="x"
            [class.is-invalid]="invalid('email')" />
          <label for="ue-email">Email</label>
          <div class="invalid-feedback">{{ fieldError('email') ?? 'Email không hợp lệ.' }}</div>
        </div>
        @if (!isEdit()) {
          <div class="row g-2">
            <div class="col-sm-6">
              <div class="form-floating mb-2">
                <input id="ue-password" type="password" class="form-control" formControlName="password"
                  autocomplete="new-password" placeholder="x" [class.is-invalid]="invalid('password')" />
                <label for="ue-password">Mật khẩu</label>
                <div class="invalid-feedback">8–72 ký tự.</div>
              </div>
            </div>
            <div class="col-sm-6">
              <div class="form-floating mb-2">
                <select id="ue-role" class="form-select" formControlName="role">
                  @for (r of assignableRoles(); track r) {
                    <option [value]="r">{{ r }} · {{ roleLabels[r] }}</option>
                  }
                </select>
                <label for="ue-role">Vai trò</label>
              </div>
            </div>
          </div>
          @if (needsBranch()) {
            <div class="form-floating mb-2">
              <select id="ue-branch" class="form-select" formControlName="branchId" [class.is-invalid]="invalid('branchId')">
                <option [ngValue]="null" disabled>Chọn chi nhánh…</option>
                @for (b of branches(); track b.id) {
                  <option [ngValue]="b.id">{{ b.code }} · {{ b.name }}</option>
                }
              </select>
              <label for="ue-branch">Chi nhánh</label>
              <div class="invalid-feedback">Vai trò này phải gắn với một chi nhánh.</div>
            </div>
          }
        }
        @if (error(); as message) {
          <div class="alert alert-danger mb-0 mt-2" role="alert">{{ message }}</div>
        }
      </form>
      <ng-container modal-footer>
        <button type="button" class="btn btn-light" (click)="closed.emit()">Hủy</button>
        <button type="submit" form="user-editor-form" class="btn btn-secondary" [disabled]="saving()">
          @if (saving()) {
            <span class="spinner-border spinner-border-sm me-1" aria-hidden="true"></span>
          }
          {{ isEdit() ? 'Lưu thay đổi' : 'Tạo người dùng' }}
        </button>
      </ng-container>
    </app-modal>
  `,
})
export class UserEditorDialog {
  private readonly api = inject(AdminApiService);
  private readonly auth = inject(AuthService);

  readonly open = input.required<boolean>();
  readonly user = input<UserSummary | null>(null);
  readonly closed = output<void>();
  readonly saved = output<UserSummary>();

  protected readonly roleLabels = ROLE_LABELS;
  protected readonly isEdit = computed(() => this.user() !== null);
  /** Only head office may create head-office accounts (backend enforces the same rule). */
  protected readonly assignableRoles = computed<readonly Role[]>(() =>
    this.auth.isHeadOffice() ? [...ALL_ROLES].reverse() : ALL_ROLES.filter((r) => !HEAD_OFFICE_ROLES.includes(r)).reverse(),
  );
  protected readonly branches = signal<Branch[]>([]);
  protected readonly saving = signal(false);
  protected readonly error = signal<string | null>(null);
  private readonly fieldErrors = signal<Partial<Record<string, string>>>({});

  protected readonly form = inject(NonNullableFormBuilder).group({
    username: ['', [Validators.required, Validators.pattern(USERNAME_PATTERN)]],
    fullName: ['', [Validators.required, Validators.maxLength(100)]],
    email: ['', [Validators.required, Validators.email, Validators.maxLength(254)]],
    password: ['', [Validators.required, Validators.minLength(8), Validators.maxLength(72)]],
    role: ['KH' as Role, [Validators.required]],
    branchId: [null as number | null],
  });
  private readonly roleValue = toSignal(this.form.controls.role.valueChanges, { initialValue: 'KH' as Role });
  protected readonly needsBranch = computed(() => !this.isEdit() && requiresBranch(this.roleValue()));

  constructor() {
    effect(() => {
      if (!this.open()) {
        return;
      }
      const u = this.user();
      this.error.set(null);
      this.fieldErrors.set({});
      this.form.reset({ username: '', fullName: u?.fullName ?? '', email: u?.email ?? '', password: '', role: 'KH', branchId: null });
      if (!u && this.branches().length === 0) {
        this.api.branches().subscribe({
          next: (list) => this.branches.set(list.filter((b) => b.status === 'ACTIVE')),
          error: () => this.branches.set([]),
        });
      }
      // Username, password and role are not editable here (role has its own dialog).
      for (const name of ['username', 'password', 'role', 'branchId'] as const) {
        if (u) {
          this.form.controls[name].disable();
        } else {
          this.form.controls[name].enable();
        }
      }
    });
  }

  protected invalid(name: keyof typeof this.form.controls): boolean {
    const c = this.form.controls[name];
    return (c.touched && c.invalid) || this.fieldErrors()[name] !== undefined;
  }

  protected fieldError(name: string): string | undefined {
    return this.fieldErrors()[name];
  }

  protected submit(): void {
    const branchMissing = this.needsBranch() && this.form.controls.branchId.value === null;
    this.fieldErrors.set(branchMissing ? { branchId: 'required' } : {});
    if (this.form.invalid || branchMissing || this.saving()) {
      this.form.markAllAsTouched();
      return;
    }
    this.saving.set(true);
    this.error.set(null);
    const v = this.form.getRawValue();
    const u = this.user();
    const request$ = u
      ? this.api.updateUser(u.id, { fullName: v.fullName, email: v.email })
      : this.api.createUser({
          username: v.username,
          email: v.email,
          fullName: v.fullName,
          password: v.password,
          role: v.role,
          branchId: requiresBranch(v.role) ? v.branchId : null,
        });
    request$.subscribe({
      next: (saved) => {
        this.saving.set(false);
        this.saved.emit(saved);
      },
      error: (err: HttpErrorResponse) => {
        const apiError = toApiError(err);
        this.error.set(apiError.detail);
        const byField: Record<string, string> = Object.fromEntries((apiError.errors ?? []).map((e) => [e.field, e.message]));
        if (apiError.code === 'USERNAME_TAKEN') {
          byField['username'] = apiError.detail;
        }
        if (apiError.code === 'EMAIL_TAKEN') {
          byField['email'] = apiError.detail;
        }
        this.fieldErrors.set(byField);
        this.saving.set(false);
      },
    });
  }
}
