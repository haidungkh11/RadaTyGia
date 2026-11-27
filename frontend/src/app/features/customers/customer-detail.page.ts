import { HttpErrorResponse } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, computed, effect, inject, input, numberAttribute, signal, untracked } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { forkJoin, Observable } from 'rxjs';

import { AuthService } from '../../core/auth/auth.service';
import { toApiError } from '../../core/http/api-error';
import { formatDecimalVi, formatIsoDateVi } from '../../shared/decimal-string';
import { Modal } from '../../shared/ui/modal';
import { ToastService } from '../../shared/ui/toast';
import { AdminApiService, Branch } from '../admin/admin-api.service';
import {
  Customer,
  CustomerApiService,
  DIRECTION_LABELS,
  ForecastNeed,
  FxDeal,
  Loan,
  OBLIGATION_TYPE_LABELS,
  Obligation,
  PRINCIPAL_MODE_LABELS,
} from './customer-api.service';
import { CustomerEditorDialog } from './customer-editor.dialog';
import { LoanEditorDialog } from './loan-editor.dialog';
import { ObligationEditorDialog } from './obligation-editor.dialog';

interface Detail {
  customer: Customer;
  obligations: Obligation[];
  loans: Loan[];
  needs: ForecastNeed[];
  deals: FxDeal[];
}

type DeleteTarget =
  | { kind: 'customer'; label: string }
  | { kind: 'obligation'; id: number; label: string }
  | { kind: 'loan'; id: number; label: string };

/** Hồ sơ khách hàng: thông tin, nghĩa vụ TTTM và khoản vay (nhập tay), nhu cầu dự kiến và giao dịch (nạp Excel). */
@Component({
  selector: 'app-customer-detail-page',
  imports: [RouterLink, Modal, CustomerEditorDialog, ObligationEditorDialog, LoanEditorDialog],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './customer-detail.page.html',
})
export class CustomerDetailPage {
  private readonly api = inject(CustomerApiService);
  private readonly adminApi = inject(AdminApiService);
  private readonly auth = inject(AuthService);
  private readonly toast = inject(ToastService);
  private readonly router = inject(Router);

  readonly id = input.required({ transform: numberAttribute });

  protected readonly amount = formatDecimalVi;
  protected readonly date = formatIsoDateVi;
  protected readonly directionLabels = DIRECTION_LABELS;
  protected readonly typeLabels = OBLIGATION_TYPE_LABELS;
  protected readonly modeLabels = PRINCIPAL_MODE_LABELS;
  protected readonly canManage = computed(() => this.auth.can('CUSTOMER_MANAGE'));

  protected readonly detail = signal<Detail | null>(null);
  protected readonly loadError = signal<string | null>(null);
  protected readonly branches = signal<Branch[]>([]);

  protected readonly customerEditorOpen = signal(false);
  protected readonly obligationEditorOpen = signal(false);
  protected readonly editingObligation = signal<Obligation | null>(null);
  protected readonly loanEditorOpen = signal(false);
  protected readonly editingLoan = signal<Loan | null>(null);
  protected readonly deleteTarget = signal<DeleteTarget | null>(null);
  protected readonly deleting = signal(false);
  protected readonly deleteError = signal<string | null>(null);

  constructor() {
    // Reload whenever the route param changes.
    effect(() => {
      this.id();
      untracked(() => this.load());
    });
  }

  protected load(): void {
    const id = this.id();
    this.loadError.set(null);
    forkJoin({
      customer: this.api.get(id),
      obligations: this.api.obligations(id),
      loans: this.api.loans(id),
      needs: this.api.forecastNeeds(id),
      deals: this.api.deals(id),
    }).subscribe({
      next: (d) => this.detail.set(d),
      error: (err: HttpErrorResponse) => this.loadError.set(toApiError(err).detail),
    });
  }

  protected editCustomer(): void {
    if (this.branches().length === 0) {
      this.adminApi.branches().subscribe({
        next: (list) => this.branches.set(list.filter((b) => b.status === 'ACTIVE')),
        error: () => this.branches.set([]),
      });
    }
    this.customerEditorOpen.set(true);
  }

  protected onCustomerSaved(c: Customer): void {
    this.customerEditorOpen.set(false);
    this.toast.success(`Đã cập nhật ${c.cif}.`);
    this.load();
  }

  protected openObligation(o: Obligation | null): void {
    this.editingObligation.set(o);
    this.obligationEditorOpen.set(true);
  }

  protected onObligationSaved(o: Obligation): void {
    this.obligationEditorOpen.set(false);
    this.toast.success(`Đã lưu nghĩa vụ ${o.code}.`);
    this.load();
  }

  protected openLoan(l: Loan | null): void {
    this.editingLoan.set(l);
    this.loanEditorOpen.set(true);
  }

  protected onLoanSaved(l: Loan): void {
    this.loanEditorOpen.set(false);
    this.toast.success(`Đã lưu khoản vay ${l.contractCode}.`);
    this.load();
  }

  protected askDelete(target: DeleteTarget): void {
    this.deleteError.set(null);
    this.deleteTarget.set(target);
  }

  protected confirmDelete(): void {
    const t = this.deleteTarget();
    if (!t || this.deleting()) {
      return;
    }
    const request$: Observable<void> =
      t.kind === 'customer'
        ? this.api.delete(this.id())
        : t.kind === 'obligation'
          ? this.api.deleteObligation(t.id)
          : this.api.deleteLoan(t.id);
    this.deleting.set(true);
    request$.subscribe({
      next: () => {
        this.deleting.set(false);
        this.deleteTarget.set(null);
        this.toast.success(`Đã xóa ${t.label}.`);
        if (t.kind === 'customer') {
          void this.router.navigateByUrl('/customers');
        } else {
          this.load();
        }
      },
      error: (err: HttpErrorResponse) => {
        this.deleting.set(false);
        this.deleteError.set(toApiError(err).detail);
      },
    });
  }

  protected sideLabel(side: 'BUY' | 'SELL'): string {
    return side === 'BUY' ? 'Khách mua' : 'Khách bán';
  }
}
