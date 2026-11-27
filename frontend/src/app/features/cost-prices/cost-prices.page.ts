import { DatePipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed, toObservable } from '@angular/core/rxjs-interop';
import { catchError, map, Observable, of, startWith, switchMap } from 'rxjs';

import { AuthService } from '../../core/auth/auth.service';
import { toApiError } from '../../core/http/api-error';
import { formatDecimalVi, formatIsoDateVi } from '../../shared/decimal-string';
import { Modal } from '../../shared/ui/modal';
import { Pagination } from '../../shared/ui/pagination';
import { ToastService } from '../../shared/ui/toast';
import { Page } from '../admin/admin-api.service';
import { CostPrice, CostPriceApiService } from './cost-price-api.service';
import { CostPriceEditorDialog, CURRENCY_SUGGESTIONS } from './cost-price-editor.dialog';

type State = { status: 'loading' } | { status: 'ok'; page: Page<CostPrice> } | { status: 'error'; message: string };
type Dialog =
  | { kind: 'none' }
  | { kind: 'create' }
  | { kind: 'edit'; record: CostPrice }
  | { kind: 'delete'; records: CostPrice[] };

@Component({
  selector: 'app-cost-prices-page',
  imports: [DatePipe, Modal, Pagination, CostPriceEditorDialog],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './cost-prices.page.html',
})
export class CostPricesPage {
  private readonly api = inject(CostPriceApiService);
  private readonly auth = inject(AuthService);
  private readonly toast = inject(ToastService);

  protected readonly formatPrice = formatDecimalVi;
  protected readonly formatDate = formatIsoDateVi;
  protected readonly currencies = CURRENCY_SUGGESTIONS;
  protected readonly canManage = computed(() => this.auth.can('COST_PRICE_MANAGE'));

  // Filters & paging
  protected readonly currency = signal('');
  protected readonly from = signal('');
  protected readonly to = signal('');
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

  // Selection (ids on the current page)
  protected readonly selected = signal<ReadonlySet<number>>(new Set());
  protected readonly rows = computed(() => this.pageData()?.items ?? []);
  protected readonly allSelected = computed(() => this.rows().length > 0 && this.rows().every((r) => this.selected().has(r.id)));
  protected readonly someSelected = computed(() => this.selected().size > 0 && !this.allSelected());

  // Dialogs
  protected readonly dialog = signal<Dialog>({ kind: 'none' });
  protected readonly busy = signal(false);
  protected readonly dialogError = signal<string | null>(null);
  protected readonly editorOpen = computed(() => ['create', 'edit'].includes(this.dialog().kind));
  protected readonly editorRecord = computed(() => {
    const d = this.dialog();
    return d.kind === 'edit' ? d.record : null;
  });
  protected readonly toDelete = computed(() => {
    const d = this.dialog();
    return d.kind === 'delete' ? d.records : [];
  });

  constructor() {
    const query = computed(() => ({
      baseCurrency: this.currency(),
      from: this.from(),
      to: this.to(),
      page: this.page(),
      size: this.size,
      reload: this.reload(),
    }));
    toObservable(query)
      .pipe(
        switchMap((q) =>
          this.api.search(q).pipe(
            map((page): State => ({ status: 'ok', page })),
            catchError((err: HttpErrorResponse) => of<State>({ status: 'error', message: toApiError(err).detail })),
            startWith<State>({ status: 'loading' }),
          ),
        ),
        takeUntilDestroyed(),
      )
      .subscribe((s) => {
        this.state.set(s);
        if (s.status !== 'loading') {
          this.selected.set(new Set());
        }
      });
  }

  // ---------------------------------------------------------------- filters

  protected setCurrency(value: string): void {
    const code = value.trim().toUpperCase();
    if (code === '' || /^[A-Z]{3}$/.test(code)) {
      this.currency.set(code);
      this.page.set(0);
    }
  }

  protected setFrom(value: string): void {
    this.from.set(value);
    this.page.set(0);
  }

  protected setTo(value: string): void {
    this.to.set(value);
    this.page.set(0);
  }

  protected clearFilters(currencyInput: HTMLInputElement, fromInput: HTMLInputElement, toInput: HTMLInputElement): void {
    currencyInput.value = '';
    fromInput.value = '';
    toInput.value = '';
    this.currency.set('');
    this.from.set('');
    this.to.set('');
    this.page.set(0);
  }

  // ---------------------------------------------------------------- selection

  protected toggleRow(id: number, checked: boolean): void {
    this.selected.update((s) => {
      const next = new Set(s);
      if (checked) {
        next.add(id);
      } else {
        next.delete(id);
      }
      return next;
    });
  }

  protected toggleAll(checked: boolean): void {
    this.selected.set(checked ? new Set(this.rows().map((r) => r.id)) : new Set());
  }

  // ---------------------------------------------------------------- dialogs

  protected openCreate(): void {
    this.dialog.set({ kind: 'create' });
  }

  protected openEdit(record: CostPrice): void {
    this.dialog.set({ kind: 'edit', record });
  }

  protected openDelete(records: CostPrice[]): void {
    this.dialogError.set(null);
    this.dialog.set({ kind: 'delete', records });
  }

  protected openDeleteSelected(): void {
    this.openDelete(this.rows().filter((r) => this.selected().has(r.id)));
  }

  protected closeDialog(): void {
    this.dialog.set({ kind: 'none' });
    this.busy.set(false);
  }

  protected onSaved(record: CostPrice): void {
    const created = this.dialog().kind === 'create';
    this.closeDialog();
    this.toast.success(
      `${created ? 'Đã thêm' : 'Đã cập nhật'} giá vốn ${record.baseCurrency}/VND ngày ${formatIsoDateVi(record.dataDate)}.`,
    );
    this.refresh();
  }

  protected confirmDelete(): void {
    const records = this.toDelete();
    if (records.length === 0 || this.busy()) {
      return;
    }
    this.busy.set(true);
    this.dialogError.set(null);
    const request$: Observable<unknown> =
      records.length === 1 ? this.api.delete(records[0].id) : this.api.deleteMany(records.map((r) => r.id));
    request$.subscribe({
      next: () => {
        this.closeDialog();
        this.toast.success(`Đã xóa ${records.length} bản ghi giá vốn.`);
        this.refresh();
      },
      error: (err: HttpErrorResponse) => {
        this.dialogError.set(toApiError(err).detail);
        this.busy.set(false);
      },
    });
  }

  protected refresh(): void {
    this.reload.update((v) => v + 1);
  }
}
