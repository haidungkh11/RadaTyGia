import { DatePipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed, toObservable } from '@angular/core/rxjs-interop';
import { catchError, map, of, startWith, switchMap } from 'rxjs';

import { toApiError } from '../../../core/http/api-error';
import { Pagination } from '../../../shared/ui/pagination';
import { AdminApiService, AuditEvent, Page } from '../admin-api.service';

type State = { status: 'loading' } | { status: 'ok'; page: Page<AuditEvent> } | { status: 'error'; message: string };

/** Action codes and labels; mirrors backend `AuditAction`. */
export const AUDIT_ACTIONS: readonly { code: string; label: string; icon: string; tone: string }[] = [
  { code: 'USER_REGISTERED', label: 'Tự đăng ký tài khoản', icon: 'ti ti-user-plus', tone: 'primary' },
  { code: 'USER_CREATED', label: 'Tạo người dùng', icon: 'ti ti-user-plus', tone: 'primary' },
  { code: 'USER_UPDATED', label: 'Sửa thông tin người dùng', icon: 'ti ti-edit', tone: 'primary' },
  { code: 'USER_ROLE_CHANGED', label: 'Đổi quyền', icon: 'ti ti-shield-cog', tone: 'secondary' },
  { code: 'USER_LOCKED', label: 'Khóa tài khoản', icon: 'ti ti-lock', tone: 'danger' },
  { code: 'USER_UNLOCKED', label: 'Mở khóa tài khoản', icon: 'ti ti-lock-open', tone: 'success' },
  { code: 'USER_PASSWORD_RESET', label: 'Đặt lại mật khẩu', icon: 'ti ti-key', tone: 'warning' },
  { code: 'PROFILE_UPDATED', label: 'Cập nhật hồ sơ cá nhân', icon: 'ti ti-user-edit', tone: 'primary' },
  { code: 'PASSWORD_CHANGED', label: 'Đổi mật khẩu cá nhân', icon: 'ti ti-key', tone: 'warning' },
  { code: 'ROLE_PERMISSIONS_UPDATED', label: 'Cập nhật phân quyền', icon: 'ti ti-shield-lock', tone: 'secondary' },
  { code: 'COST_PRICE_CREATED', label: 'Thêm giá vốn', icon: 'ti ti-report-money', tone: 'primary' },
  { code: 'COST_PRICE_UPDATED', label: 'Cập nhật giá vốn', icon: 'ti ti-edit', tone: 'secondary' },
  { code: 'COST_PRICE_DELETED', label: 'Xóa giá vốn', icon: 'ti ti-trash', tone: 'danger' },
  { code: 'GAP_CURVE_UPDATED', label: 'Cập nhật đường cong gap', icon: 'ti ti-chart-line', tone: 'secondary' },
];

@Component({
  selector: 'app-audit-page',
  imports: [DatePipe, Pagination],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './audit.page.html',
})
export class AuditPage {
  private readonly api = inject(AdminApiService);

  protected readonly actions = AUDIT_ACTIONS;
  protected readonly action = signal('');
  protected readonly page = signal(0);
  protected readonly size = 20;
  private readonly reload = signal(0);

  protected readonly state = signal<State>({ status: 'loading' });
  protected readonly pageData = computed(() => {
    const s = this.state();
    return s.status === 'ok' ? s.page : null;
  });
  protected readonly errorMessage = computed(() => {
    const s = this.state();
    return s.status === 'error' ? s.message : '';
  });

  constructor() {
    toObservable(computed(() => ({ action: this.action(), page: this.page(), reload: this.reload() })))
      .pipe(
        switchMap((q) =>
          this.api.auditEvents(q.page, this.size, q.action || undefined).pipe(
            map((page): State => ({ status: 'ok', page })),
            catchError((err: HttpErrorResponse) => of<State>({ status: 'error', message: toApiError(err).detail })),
            startWith<State>({ status: 'loading' }),
          ),
        ),
        takeUntilDestroyed(),
      )
      .subscribe((s) => this.state.set(s));
  }

  protected setAction(value: string): void {
    this.action.set(value);
    this.page.set(0);
  }

  protected refresh(): void {
    this.reload.update((v) => v + 1);
  }

  protected meta(code: string) {
    return AUDIT_ACTIONS.find((a) => a.code === code) ?? { code, label: code, icon: 'ti ti-point', tone: 'primary' };
  }
}
