import { HttpErrorResponse } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed, toObservable, toSignal } from '@angular/core/rxjs-interop';
import { FormControl, ReactiveFormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { catchError, debounceTime, distinctUntilChanged, map, of, startWith, switchMap } from 'rxjs';

import { AuthService } from '../../core/auth/auth.service';
import { toApiError } from '../../core/http/api-error';
import { formatDecimalVi } from '../../shared/decimal-string';
import { Pagination } from '../../shared/ui/pagination';
import { ToastService } from '../../shared/ui/toast';
import { AdminApiService, Branch, Page } from '../admin/admin-api.service';
import { Customer, CustomerApiService } from './customer-api.service';
import { ExcelImportDialog } from '../data-import/excel-import.dialog';
import { CustomerEditorDialog } from './customer-editor.dialog';

type ListState = { status: 'loading' } | { status: 'ok'; page: Page<Customer> } | { status: 'error'; message: string };

/**
 * Danh sách khách hàng doanh nghiệp. Branch users only ever get their branch (backend scoping); head office can
 * filter by branch. Managing requires CUSTOMER_MANAGE.
 */
@Component({
  selector: 'app-customers-page',
  imports: [ReactiveFormsModule, RouterLink, Pagination, CustomerEditorDialog, ExcelImportDialog],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './customers.page.html',
})
export class CustomersPage {
  private readonly api = inject(CustomerApiService);
  private readonly adminApi = inject(AdminApiService);
  private readonly auth = inject(AuthService);
  private readonly toast = inject(ToastService);

  protected readonly formatAmount = formatDecimalVi;
  protected readonly canManage = computed(() => this.auth.can('CUSTOMER_MANAGE'));
  /** Excel import replaces obligations / loans of every branch, so the backend allows it to head office only. */
  protected readonly canImport = computed(() => this.canManage() && this.auth.isHeadOffice());
  protected readonly importOpen = signal(false);
  protected readonly isHeadOffice = computed(() => this.auth.isHeadOffice());
  protected readonly myBranch = computed(() => this.auth.user()?.branchName ?? null);

  protected readonly search = new FormControl('', { nonNullable: true });
  private readonly q = toSignal(this.search.valueChanges.pipe(debounceTime(300), distinctUntilChanged()), { initialValue: '' });
  protected readonly branchFilter = signal<number | null>(null);
  protected readonly page = signal(0);
  protected readonly size = 20;
  private readonly reload = signal(0);

  protected readonly branches = signal<Branch[]>([]);
  protected readonly state = signal<ListState>({ status: 'loading' });
  protected readonly pageData = computed(() => {
    const s = this.state();
    return s.status === 'ok' ? s.page : null;
  });
  protected readonly errorMessage = computed(() => {
    const s = this.state();
    return s.status === 'error' ? s.message : '';
  });

  protected readonly editorOpen = signal(false);
  protected readonly editing = signal<Customer | null>(null);

  constructor() {
    const query = computed(() => ({ q: this.q(), branch: this.branchFilter(), page: this.page(), reload: this.reload() }));
    toObservable(query)
      .pipe(
        switchMap((p) =>
          this.api.search(p.q, p.branch, p.page, this.size).pipe(
            map((page): ListState => ({ status: 'ok', page })),
            catchError((err: HttpErrorResponse) => of<ListState>({ status: 'error', message: toApiError(err).detail })),
            startWith<ListState>({ status: 'loading' }),
          ),
        ),
        takeUntilDestroyed(),
      )
      .subscribe((s) => this.state.set(s));
    this.search.valueChanges.pipe(takeUntilDestroyed()).subscribe(() => this.page.set(0));
    if (this.auth.can('USER_VIEW') || this.auth.can('BRANCH_MANAGE')) {
      this.adminApi.branches().subscribe({ next: (list) => this.branches.set(list), error: () => this.branches.set([]) });
    }
  }

  protected setBranch(value: string): void {
    this.branchFilter.set(value === '' ? null : Number(value));
    this.page.set(0);
  }

  protected openCreate(): void {
    this.editing.set(null);
    this.editorOpen.set(true);
  }

  protected onSaved(customer: Customer): void {
    const created = this.editing() === null;
    this.editorOpen.set(false);
    this.toast.success(created ? `Đã thêm khách hàng ${customer.cif}.` : `Đã cập nhật ${customer.cif}.`);
    this.reload.update((v) => v + 1);
  }

  protected onImported(): void {
    this.reload.update((v) => v + 1);
  }

  protected refresh(): void {
    this.reload.update((v) => v + 1);
  }

  protected activeBranches(): Branch[] {
    return this.branches().filter((b) => b.status === 'ACTIVE');
  }
}
