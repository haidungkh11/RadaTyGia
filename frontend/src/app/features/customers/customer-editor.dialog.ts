import { HttpErrorResponse } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, computed, effect, inject, input, output, signal } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';

import { toApiError } from '../../core/http/api-error';
import { Modal } from '../../shared/ui/modal';
import { Branch } from '../admin/admin-api.service';
import { AMOUNT_PATTERN, Customer, CustomerApiService, RmOption, normalizeDecimalInput } from './customer-api.service';

/** Create (customer = null) or edit a customer. Client validators mirror backend `CustomerRequest`. */
@Component({
  selector: 'app-customer-editor-dialog',
  imports: [ReactiveFormsModule, Modal],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <app-modal [open]="open()" [title]="customer() ? 'Cập nhật khách hàng' : 'Thêm khách hàng'" size="lg" (closed)="closed.emit()">
      <form [formGroup]="form" (ngSubmit)="submit()" id="customer-form" novalidate>
        <div class="row g-2">
          <div class="col-md-4">
            <div class="form-floating">
              <input id="cu-cif" class="form-control text-uppercase" formControlName="cif" placeholder="x" [class.is-invalid]="invalid('cif')" />
              <label for="cu-cif">CIF</label>
              <div class="invalid-feedback">1–30 ký tự: chữ, số, . _ -</div>
            </div>
          </div>
          <div class="col-md-8">
            <div class="form-floating">
              <input id="cu-name" class="form-control" formControlName="name" placeholder="x" [class.is-invalid]="invalid('name')" />
              <label for="cu-name">Tên doanh nghiệp</label>
              <div class="invalid-feedback">Bắt buộc, tối đa 200 ký tự.</div>
            </div>
          </div>
          <div class="col-md-4">
            <div class="form-floating">
              <input id="cu-segment" class="form-control" formControlName="segment" placeholder="x" list="segments" [class.is-invalid]="invalid('segment')" />
              <label for="cu-segment">Phân khúc</label>
              <datalist id="segments"><option value="KHL"></option><option value="SME"></option><option value="FDI"></option></datalist>
              <div class="invalid-feedback">Bắt buộc, tối đa 20 ký tự.</div>
            </div>
          </div>
          <div class="col-md-4">
            <div class="form-floating">
              <select id="cu-branch" class="form-select" formControlName="branchId" [class.is-invalid]="invalid('branchId')">
                <option [ngValue]="null" disabled>Chọn chi nhánh…</option>
                @for (b of branches(); track b.id) {
                  <option [ngValue]="b.id">{{ b.code }} · {{ b.name }}</option>
                }
              </select>
              <label for="cu-branch">Chi nhánh</label>
              <div class="invalid-feedback">Chọn chi nhánh.</div>
            </div>
          </div>
          <div class="col-md-4">
            <div class="form-floating">
              <select id="cu-rm" class="form-select" formControlName="primaryRmId">
                <option [ngValue]="null">Chưa phân công</option>
                @for (r of rmOptions(); track r.id) {
                  <option [ngValue]="r.id">{{ r.fullName }} (&#64;{{ r.username }})</option>
                }
              </select>
              <label for="cu-rm">Người phụ trách chính</label>
            </div>
          </div>
          <div class="col-md-4">
            <div class="form-floating">
              <select id="cu-revenue" class="form-select" formControlName="mainRevenueCurrency">
                <option value="VND">VND</option>
                <option value="USD">USD</option>
                <option value="EUR">EUR</option>
              </select>
              <label for="cu-revenue">Nguồn thu chính</label>
            </div>
          </div>
          <div class="col-md-4">
            <div class="form-floating">
              <input id="cu-limit" class="form-control text-end" formControlName="derivativeLimitUsd" inputmode="decimal" placeholder="x"
                [class.is-invalid]="invalid('derivativeLimitUsd')" />
              <label for="cu-limit">Hạn mức phái sinh còn (USD)</label>
              <div class="invalid-feedback">Số không âm, tối đa 2 chữ số thập phân (dấu chấm).</div>
            </div>
          </div>
          <div class="col-md-4">
            <div class="form-floating">
              <input id="cu-loan-limit" class="form-control text-end" formControlName="fxLoanLimitUsd" inputmode="decimal" placeholder="x"
                [class.is-invalid]="invalid('fxLoanLimitUsd')" />
              <label for="cu-loan-limit">Hạn mức vay ngoại tệ còn (USD, không bắt buộc)</label>
              <div class="invalid-feedback">Số không âm, tối đa 2 chữ số thập phân (dấu chấm).</div>
            </div>
          </div>
          <div class="col-12">
            <div class="form-check">
              <input id="cu-eligible" type="checkbox" class="form-check-input" formControlName="usdLoanEligible" />
              <label for="cu-eligible" class="form-check-label">Đủ điều kiện vay USD</label>
            </div>
          </div>
        </div>
        @if (error(); as message) {
          <div class="alert alert-danger mb-0 mt-3" role="alert">{{ message }}</div>
        }
      </form>
      <ng-container modal-footer>
        <button type="button" class="btn btn-light" (click)="closed.emit()">Hủy</button>
        <button type="submit" form="customer-form" class="btn btn-secondary" [disabled]="saving()">
          @if (saving()) {
            <span class="spinner-border spinner-border-sm me-1" aria-hidden="true"></span>
          }
          Lưu
        </button>
      </ng-container>
    </app-modal>
  `,
})
export class CustomerEditorDialog {
  private readonly api = inject(CustomerApiService);

  readonly open = input.required<boolean>();
  readonly customer = input<Customer | null>(null);
  readonly branches = input.required<Branch[]>();
  readonly closed = output<void>();
  readonly saved = output<Customer>();

  protected readonly saving = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly rmOptions = signal<RmOption[]>([]);

  protected readonly form = inject(NonNullableFormBuilder).group({
    cif: ['', [Validators.required, Validators.pattern(/^[A-Za-z0-9._-]{1,30}$/)]],
    name: ['', [Validators.required, Validators.maxLength(200)]],
    segment: ['', [Validators.required, Validators.maxLength(20)]],
    branchId: [null as number | null, [Validators.required]],
    primaryRmId: [null as number | null],
    mainRevenueCurrency: ['VND'],
    usdLoanEligible: [false],
    derivativeLimitUsd: ['', [Validators.required]],
    fxLoanLimitUsd: [''],
  });
  private readonly branchValue = toSignal(this.form.controls.branchId.valueChanges, { initialValue: null });
  protected readonly isEdit = computed(() => this.customer() !== null);

  constructor() {
    effect(() => {
      if (!this.open()) {
        return;
      }
      const c = this.customer();
      this.error.set(null);
      this.form.reset({
        cif: c?.cif ?? '',
        name: c?.name ?? '',
        segment: c?.segment ?? '',
        branchId: c?.branchId ?? null,
        primaryRmId: c?.primaryRmId ?? null,
        mainRevenueCurrency: c?.mainRevenueCurrency ?? 'VND',
        usdLoanEligible: c?.usdLoanEligible ?? false,
        derivativeLimitUsd: c?.derivativeLimitUsd ?? '',
        fxLoanLimitUsd: c?.fxLoanLimitUsd ?? '',
      });
    });
    // RM options follow the selected branch.
    effect(() => {
      const branchId = this.branchValue();
      this.rmOptions.set([]);
      if (branchId === null) {
        return;
      }
      this.api.rmOptions(branchId).subscribe({
        next: (list) => {
          this.rmOptions.set(list);
          const rm = this.form.controls.primaryRmId.value;
          if (rm !== null && !list.some((r) => r.id === rm)) {
            this.form.controls.primaryRmId.setValue(null);
          }
        },
        error: () => this.rmOptions.set([]),
      });
    });
  }

  protected invalid(name: keyof typeof this.form.controls): boolean {
    const c = this.form.controls[name];
    if (name === 'derivativeLimitUsd' || name === 'fxLoanLimitUsd') {
      const v = normalizeDecimalInput(c.value as string);
      const bad = v !== '' && !AMOUNT_PATTERN.test(v);
      return (c.touched && (c.invalid || bad)) || (bad && c.dirty);
    }
    return c.touched && c.invalid;
  }

  protected submit(): void {
    const v = this.form.getRawValue();
    const limit = normalizeDecimalInput(v.derivativeLimitUsd);
    const loanLimit = normalizeDecimalInput(v.fxLoanLimitUsd);
    const decimalsOk = AMOUNT_PATTERN.test(limit) && (loanLimit === '' || AMOUNT_PATTERN.test(loanLimit));
    if (this.form.invalid || !decimalsOk || v.branchId === null || this.saving()) {
      this.form.markAllAsTouched();
      return;
    }
    this.saving.set(true);
    this.error.set(null);
    const current = this.customer();
    const body = {
      cif: v.cif.trim(),
      name: v.name.trim(),
      segment: v.segment.trim(),
      branchId: v.branchId,
      primaryRmId: v.primaryRmId,
      mainRevenueCurrency: v.mainRevenueCurrency,
      usdLoanEligible: v.usdLoanEligible,
      derivativeLimitUsd: limit,
      fxLoanLimitUsd: loanLimit === '' ? null : loanLimit,
    };
    const request$ = current ? this.api.update(current.id, { ...body, version: current.version }) : this.api.create(body);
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
