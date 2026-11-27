import { DatePipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed, toObservable, toSignal } from '@angular/core/rxjs-interop';
import { FormControl, NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { catchError, debounceTime, distinctUntilChanged, map, Observable, of, startWith, switchMap } from 'rxjs';

import { ALL_ROLES, HEAD_OFFICE_ROLES, ROLE_LABELS, Role, UserStatus, UserSummary, isHeadOfficeRole, requiresBranch } from '../../../core/auth/auth.models';
import { AuthService } from '../../../core/auth/auth.service';
import { toApiError } from '../../../core/http/api-error';
import { initialsOf } from '../../../core/layout/admin-layout';
import { Modal } from '../../../shared/ui/modal';
import { Pagination } from '../../../shared/ui/pagination';
import { RoleBadge, StatusBadge } from '../../../shared/ui/role-badge';
import { ToastService } from '../../../shared/ui/toast';
import { AdminApiService, Branch, Page } from '../admin-api.service';
import { UserEditorDialog } from './user-editor.dialog';

type Dialog =
  | { kind: 'none' }
  | { kind: 'create' }
  | { kind: 'edit'; user: UserSummary }
  | { kind: 'role'; user: UserSummary }
  | { kind: 'reset'; user: UserSummary }
  | { kind: 'lock'; user: UserSummary };

type ListState = { status: 'loading' } | { status: 'ok'; page: Page<UserSummary> } | { status: 'error'; message: string };

@Component({
  selector: 'app-users-page',
  imports: [DatePipe, ReactiveFormsModule, Modal, Pagination, RoleBadge, StatusBadge, UserEditorDialog],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './users.page.html',
})
export class UsersPage {
  private readonly api = inject(AdminApiService);
  private readonly auth = inject(AuthService);
  private readonly toast = inject(ToastService);

  protected readonly roles: readonly Role[] = ALL_ROLES;
  protected readonly roleLabels = ROLE_LABELS;
  protected readonly initialsOf = initialsOf;

  // Filters
  protected readonly search = new FormControl('', { nonNullable: true });
  protected readonly role = signal<Role | ''>('');
  protected readonly status = signal<UserStatus | ''>('');
  protected readonly page = signal(0);
  protected readonly size = 10;
  private readonly reload = signal(0);
  private readonly q = toSignalDebounced(this.search);

  private readonly query = computed(() => ({
    q: this.q(),
    role: this.role(),
    status: this.status(),
    page: this.page(),
    size: this.size,
    reload: this.reload(),
  }));

  protected readonly state = signal<ListState>({ status: 'loading' });
  protected readonly pageData = computed(() => {
    const s = this.state();
    return s.status === 'ok' ? s.page : null;
  });
  protected readonly errorMessage = computed(() => {
    const s = this.state();
    return s.status === 'error' ? s.message : '';
  });

  // Permissions (UX only)
  protected readonly canCreate = computed(() => this.auth.can('USER_CREATE'));
  protected readonly canUpdate = computed(() => this.auth.can('USER_UPDATE'));
  protected readonly canAssignRole = computed(() => this.auth.can('USER_ROLE_ASSIGN'));
  protected readonly canLock = computed(() => this.auth.can('USER_LOCK'));
  protected readonly canReset = computed(() => this.auth.can('USER_PASSWORD_RESET'));
  protected readonly isHeadOffice = computed(() => this.auth.isHeadOffice());
  protected readonly me = this.auth.user;

  // Dialogs
  protected readonly dialog = signal<Dialog>({ kind: 'none' });
  protected readonly busy = signal(false);
  protected readonly dialogError = signal<string | null>(null);
  protected readonly roleControl = new FormControl<Role>('KH', { nonNullable: true });
  protected readonly branchControl = new FormControl<number | null>(null);
  protected readonly requiresBranch = requiresBranch;
  private readonly roleValue = toSignal(this.roleControl.valueChanges, { initialValue: this.roleControl.value });
  private readonly branchValue = toSignal(this.branchControl.valueChanges, { initialValue: this.branchControl.value });
  /** Active branches for the role dialog (loaded lazily the first time it opens). */
  protected readonly branches = signal<Branch[]>([]);
  protected readonly roleUnchanged = computed(() => {
    const u = this.target();
    const role = this.roleValue();
    return u !== null && u.role === role && (!requiresBranch(role) || (u.branchId ?? null) === this.branchValue());
  });
  protected readonly resetForm = inject(NonNullableFormBuilder).group({
    newPassword: ['', [Validators.required, Validators.minLength(8), Validators.maxLength(72)]],
  });

  protected readonly editorOpen = computed(() => ['create', 'edit'].includes(this.dialog().kind));
  protected readonly editorUser = computed(() => {
    const d = this.dialog();
    return d.kind === 'edit' ? d.user : null;
  });
  protected readonly target = computed(() => {
    const d = this.dialog();
    return 'user' in d ? d.user : null;
  });

  constructor() {
    toObservable(this.query)
      .pipe(
        switchMap((q) =>
          this.api.searchUsers(q).pipe(
            map((page): ListState => ({ status: 'ok', page })),
            catchError((err: HttpErrorResponse) => of<ListState>({ status: 'error', message: toApiError(err).detail })),
            startWith<ListState>({ status: 'loading' }),
          ),
        ),
        takeUntilDestroyed(),
      )
      .subscribe((s) => this.state.set(s));
    // Any filter change returns to the first page.
    this.search.valueChanges.pipe(takeUntilDestroyed()).subscribe(() => this.page.set(0));
  }

  protected setRole(value: string): void {
    this.role.set(value as Role | '');
    this.page.set(0);
  }

  protected setStatus(value: string): void {
    this.status.set(value as UserStatus | '');
    this.page.set(0);
  }

  protected isSelf(user: UserSummary): boolean {
    return this.me()?.id === user.id;
  }

  /** Non-head-office operators cannot act on head-office accounts (backend enforces the same rule). */
  protected canManage(user: UserSummary): boolean {
    return !isHeadOfficeRole(user.role) || this.isHeadOffice();
  }

  protected assignableRoles(): readonly Role[] {
    return this.isHeadOffice() ? this.roles : this.roles.filter((r) => !HEAD_OFFICE_ROLES.includes(r));
  }

  protected openDialog(d: Dialog): void {
    this.dialogError.set(null);
    if (d.kind === 'role') {
      this.roleControl.setValue(d.user.role);
      this.branchControl.setValue(d.user.branchId ?? null);
      this.loadBranches();
    }
    if (d.kind === 'reset') {
      this.resetForm.reset();
    }
    this.dialog.set(d);
  }

  protected closeDialog(): void {
    this.dialog.set({ kind: 'none' });
    this.busy.set(false);
  }

  protected onSaved(user: UserSummary): void {
    const created = this.dialog().kind === 'create';
    this.closeDialog();
    this.toast.success(created ? `Đã tạo tài khoản ${user.username}.` : `Đã cập nhật ${user.username}.`);
    this.refresh();
  }

  protected submitRole(): void {
    const user = this.target();
    if (!user) {
      return;
    }
    const role = this.roleControl.value;
    const branchId = requiresBranch(role) ? this.branchControl.value : null;
    if (requiresBranch(role) && branchId === null) {
      this.dialogError.set(`Vai trò ${ROLE_LABELS[role]} phải gắn với một chi nhánh.`);
      return;
    }
    this.run(this.api.changeRole(user.id, role, branchId), `Đã đổi vai trò ${user.username} thành ${ROLE_LABELS[role]}.`);
  }

  protected submitReset(): void {
    const user = this.target();
    if (!user || this.resetForm.invalid) {
      this.resetForm.markAllAsTouched();
      return;
    }
    this.run(this.api.resetPassword(user.id, this.resetForm.getRawValue().newPassword), `Đã đặt lại mật khẩu cho ${user.username}.`);
  }

  protected submitLockToggle(): void {
    const user = this.target();
    if (!user) {
      return;
    }
    const locking = user.status === 'ACTIVE';
    this.run(
      locking ? this.api.lock(user.id) : this.api.unlock(user.id),
      locking ? `Đã khóa ${user.username}.` : `Đã mở khóa ${user.username}.`,
    );
  }

  private loadBranches(): void {
    if (this.branches().length > 0) {
      return;
    }
    this.api.branches().subscribe({
      next: (list) => this.branches.set(list.filter((b) => b.status === 'ACTIVE')),
      error: (err: HttpErrorResponse) => this.dialogError.set(toApiError(err).detail),
    });
  }

  protected refresh(): void {
    this.reload.update((v) => v + 1);
  }

  private run(request$: Observable<unknown>, successMessage: string): void {
    if (this.busy()) {
      return;
    }
    this.busy.set(true);
    this.dialogError.set(null);
    request$.subscribe({
      next: () => {
        this.closeDialog();
        this.toast.success(successMessage);
        this.refresh();
      },
      error: (err: HttpErrorResponse) => {
        this.dialogError.set(toApiError(err).detail);
        this.busy.set(false);
      },
    });
  }
}

/** Debounced signal of a text control (300 ms) for server-side search. */
function toSignalDebounced(control: FormControl<string>) {
  const value = signal(control.value);
  control.valueChanges
    .pipe(debounceTime(300), distinctUntilChanged(), takeUntilDestroyed())
    .subscribe((v) => value.set(v));
  return value.asReadonly();
}
