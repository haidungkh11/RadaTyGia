import { HttpErrorResponse } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, computed, effect, inject, input, output, signal } from '@angular/core';
import { takeUntilDestroyed, toSignal } from '@angular/core/rxjs-interop';
import {
  AbstractControl,
  NonNullableFormBuilder,
  ReactiveFormsModule,
  ValidationErrors,
  Validators,
} from '@angular/forms';

import { toApiError } from '../../core/http/api-error';
import { compareDecimalStrings, formatDecimalVi } from '../../shared/decimal-string';
import { Modal } from '../../shared/ui/modal';
import { CostPrice, CostPriceApiService } from './cost-price-api.service';

/** Same rule as the backend: up to 13 integer and 6 fraction digits, "." as decimal separator. */
export const PRICE_PATTERN = /^\d{1,13}(\.\d{1,6})?$/;
/** Input suggestions only; the backend validates any ISO 4217 code. */
export const CURRENCY_SUGGESTIONS = ['USD', 'EUR', 'JPY', 'GBP', 'AUD', 'CAD', 'CHF', 'CNY', 'SGD', 'HKD', 'KRW', 'THB'];

/** Rejects zero and sell < buy using exact string comparison (no floating point). */
export function priceRules(group: AbstractControl): ValidationErrors | null {
  const buy = String(group.get('bankBuyPrice')?.value ?? '');
  const sell = String(group.get('bankSellPrice')?.value ?? '');
  if (!PRICE_PATTERN.test(buy) || !PRICE_PATTERN.test(sell)) {
    return null;
  }
  if (compareDecimalStrings(buy, '0') === 0 || compareDecimalStrings(sell, '0') === 0) {
    return { zeroPrice: true };
  }
  return compareDecimalStrings(sell, buy) < 0 ? { sellBelowBuy: true } : null;
}

function todayIso(): string {
  const d = new Date();
  const pad = (n: number) => String(n).padStart(2, '0');
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`;
}

/** Strips grouping commas/spaces users may paste ("25,350.5" → "25350.5"). */
function normalizePrice(value: string): string {
  return value.trim().replace(/[\s,]/g, '');
}

@Component({
  selector: 'app-cost-price-editor-dialog',
  imports: [ReactiveFormsModule, Modal],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <app-modal [open]="open()" [title]="isEdit() ? 'Cập nhật giá vốn' : 'Thêm giá vốn'" (closed)="closed.emit()">
      <form [formGroup]="form" (ngSubmit)="submit()" id="cost-price-form" novalidate>
        <div class="row g-2">
          <div class="col-sm-6">
            <div class="form-floating mb-2">
              <input id="cp-currency" class="form-control text-uppercase" formControlName="baseCurrency" placeholder="x"
                list="cp-currency-list" maxlength="3" autocomplete="off" [class.is-invalid]="invalid('baseCurrency')" />
              <label for="cp-currency">Ngoại tệ (giá tính bằng VND)</label>
              <datalist id="cp-currency-list">
                @for (c of currencies; track c) {
                  <option [value]="c"></option>
                }
              </datalist>
              <div class="invalid-feedback">Mã 3 chữ cái theo ISO 4217, ví dụ USD.</div>
            </div>
          </div>
          <div class="col-sm-6">
            <div class="form-floating mb-2">
              <input id="cp-date" type="date" class="form-control" formControlName="dataDate" placeholder="x"
                [class.is-invalid]="invalid('dataDate')" />
              <label for="cp-date">Ngày dữ liệu</label>
              <div class="invalid-feedback">Vui lòng chọn ngày dữ liệu.</div>
            </div>
          </div>
          <div class="col-sm-6">
            <div class="form-floating mb-1">
              <input id="cp-buy" class="form-control text-end" formControlName="bankBuyPrice" placeholder="x"
                inputmode="decimal" autocomplete="off" [class.is-invalid]="invalid('bankBuyPrice')" />
              <label for="cp-buy">Giá ngân hàng mua</label>
              <div class="invalid-feedback">Số dương, dấu chấm thập phân, tối đa 6 số lẻ.</div>
            </div>
            <small class="text-muted d-block text-end mb-2">{{ buyPreview() }}</small>
          </div>
          <div class="col-sm-6">
            <div class="form-floating mb-1">
              <input id="cp-sell" class="form-control text-end" formControlName="bankSellPrice" placeholder="x"
                inputmode="decimal" autocomplete="off" [class.is-invalid]="invalid('bankSellPrice')" />
              <label for="cp-sell">Giá ngân hàng bán</label>
              <div class="invalid-feedback">Số dương, dấu chấm thập phân, tối đa 6 số lẻ.</div>
            </div>
            <small class="text-muted d-block text-end mb-2">{{ sellPreview() }}</small>
          </div>
        </div>
        <small class="text-muted">Nhập số không có dấu phân cách hàng nghìn, dùng dấu chấm cho phần lẻ. Ví dụ: 25350.5</small>
        @if (form.touched && form.hasError('sellBelowBuy')) {
          <div class="alert alert-warning mt-2 mb-0 py-2" role="alert">Giá bán phải lớn hơn hoặc bằng giá mua.</div>
        }
        @if (form.touched && form.hasError('zeroPrice')) {
          <div class="alert alert-warning mt-2 mb-0 py-2" role="alert">Giá phải lớn hơn 0.</div>
        }
        @if (error(); as message) {
          <div class="alert alert-danger mt-2 mb-0" role="alert">{{ message }}</div>
        }
      </form>
      <ng-container modal-footer>
        <button type="button" class="btn btn-light" (click)="closed.emit()">Hủy</button>
        <button type="submit" form="cost-price-form" class="btn btn-secondary" [disabled]="saving()">
          @if (saving()) {
            <span class="spinner-border spinner-border-sm me-1" aria-hidden="true"></span>
          }
          {{ isEdit() ? 'Cập nhật' : 'Thêm giá vốn' }}
        </button>
      </ng-container>
    </app-modal>
  `,
})
export class CostPriceEditorDialog {
  private readonly api = inject(CostPriceApiService);

  readonly open = input.required<boolean>();
  readonly record = input<CostPrice | null>(null);
  readonly closed = output<void>();
  readonly saved = output<CostPrice>();

  protected readonly currencies = CURRENCY_SUGGESTIONS;
  protected readonly isEdit = computed(() => this.record() !== null);
  protected readonly saving = signal(false);
  protected readonly error = signal<string | null>(null);

  protected readonly form = inject(NonNullableFormBuilder).group(
    {
      baseCurrency: ['USD', [Validators.required, Validators.pattern(/^[A-Za-z]{3}$/)]],
      dataDate: [todayIso(), [Validators.required]],
      bankBuyPrice: ['', [Validators.required, Validators.pattern(PRICE_PATTERN)]],
      bankSellPrice: ['', [Validators.required, Validators.pattern(PRICE_PATTERN)]],
    },
    { validators: priceRules },
  );

  private readonly values = toSignal(this.form.valueChanges, { initialValue: this.form.getRawValue() });
  protected readonly buyPreview = computed(() => preview(this.values().bankBuyPrice));
  protected readonly sellPreview = computed(() => preview(this.values().bankSellPrice));

  constructor() {
    effect(() => {
      if (!this.open()) {
        return;
      }
      const r = this.record();
      this.error.set(null);
      this.saving.set(false);
      this.form.reset({
        baseCurrency: r?.baseCurrency ?? 'USD',
        dataDate: r?.dataDate ?? todayIso(),
        bankBuyPrice: r ? trimZeros(r.bankBuyPrice) : '',
        bankSellPrice: r ? trimZeros(r.bankSellPrice) : '',
      });
    });
    // Accept pasted "25,350.5" by removing grouping characters as the user types.
    for (const name of ['bankBuyPrice', 'bankSellPrice'] as const) {
      const control = this.form.controls[name];
      control.valueChanges.pipe(takeUntilDestroyed()).subscribe((v) => {
        const cleaned = normalizePrice(v);
        if (cleaned !== v) {
          control.setValue(cleaned, { emitEvent: false });
        }
      });
    }
  }

  protected invalid(name: keyof typeof this.form.controls): boolean {
    const c = this.form.controls[name];
    return c.touched && c.invalid;
  }

  protected submit(): void {
    if (this.form.invalid || this.saving()) {
      this.form.markAllAsTouched();
      return;
    }
    this.saving.set(true);
    this.error.set(null);
    const v = this.form.getRawValue();
    const body = { ...v, baseCurrency: v.baseCurrency.toUpperCase() };
    const r = this.record();
    const request$ = r ? this.api.update(r.id, { ...body, version: r.version }) : this.api.create(body);
    request$.subscribe({
      next: (saved) => {
        this.saving.set(false);
        this.saved.emit(saved);
      },
      error: (err: HttpErrorResponse) => {
        this.error.set(toApiError(err).detail);
        this.saving.set(false);
      },
    });
  }
}

function preview(value: string | undefined): string {
  return value && PRICE_PATTERN.test(value) ? `${formatDecimalVi(value)} VND` : '';
}

/** "25350.500000" → "25350.5" for editing (string operation, no rounding). */
function trimZeros(value: string): string {
  return value.includes('.') ? value.replace(/0+$/, '').replace(/\.$/, '') : value;
}
