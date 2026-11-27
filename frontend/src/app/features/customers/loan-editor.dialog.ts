import { HttpErrorResponse } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, effect, inject, input, output, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';

import { toApiError } from '../../core/http/api-error';
import { Modal } from '../../shared/ui/modal';
import {
  AMOUNT_PATTERN,
  CustomerApiService,
  Loan,
  LoanRequest,
  PCT_PATTERN,
  PRINCIPAL_MODE_LABELS,
  PrincipalMode,
  normalizeDecimalInput,
} from './customer-api.service';

/** Create / edit a loan contract (khoan_vay). */
@Component({
  selector: 'app-loan-editor-dialog',
  imports: [ReactiveFormsModule, Modal],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <app-modal [open]="open()" [title]="loan() ? 'Cập nhật khoản vay' : 'Thêm khoản vay'" size="lg" (closed)="closed.emit()">
      <form [formGroup]="form" (ngSubmit)="submit()" id="loan-form" novalidate>
        <div class="row g-2">
          <div class="col-md-4">
            <div class="form-floating">
              <input id="ln-code" class="form-control text-uppercase" formControlName="contractCode" placeholder="x" [class.is-invalid]="bad('contractCode')" />
              <label for="ln-code">Mã khế ước</label>
              <div class="invalid-feedback">1–40 ký tự: chữ, số, . / _ -</div>
            </div>
          </div>
          <div class="col-md-2">
            <div class="form-floating">
              <input id="ln-ccy" class="form-control text-uppercase" formControlName="currency" maxlength="3" placeholder="x" [class.is-invalid]="bad('currency')" />
              <label for="ln-ccy">Tiền tệ</label>
            </div>
          </div>
          <div class="col-md-3">
            <div class="form-floating">
              <input id="ln-out" class="form-control text-end" formControlName="outstanding" inputmode="decimal" placeholder="x" [class.is-invalid]="bad('outstanding')" />
              <label for="ln-out">Dư nợ</label>
              <div class="invalid-feedback">Số dương, tối đa 2 chữ số thập phân.</div>
            </div>
          </div>
          <div class="col-md-3">
            <div class="form-floating">
              <input id="ln-rate" class="form-control text-end" formControlName="ratePct" inputmode="decimal" placeholder="x" [class.is-invalid]="bad('ratePct')" />
              <label for="ln-rate">Lãi suất (%/năm)</label>
              <div class="invalid-feedback">Tối đa 4 chữ số thập phân.</div>
            </div>
          </div>
          <div class="col-md-3">
            <div class="form-floating">
              <input id="ln-disb" type="date" class="form-control" formControlName="disbursementDate" [class.is-invalid]="bad('disbursementDate')" />
              <label for="ln-disb">Ngày giải ngân</label>
            </div>
          </div>
          <div class="col-md-3">
            <div class="form-floating">
              <input id="ln-mat" type="date" class="form-control" formControlName="maturityDate" [class.is-invalid]="bad('maturityDate')" />
              <label for="ln-mat">Ngày đáo hạn</label>
              <div class="invalid-feedback">Phải sau ngày giải ngân.</div>
            </div>
          </div>
          <div class="col-md-2">
            <div class="form-floating">
              <select id="ln-basis" class="form-select" formControlName="dayBasis">
                <option [ngValue]="365">365</option>
                <option [ngValue]="360">360</option>
              </select>
              <label for="ln-basis">Cơ sở ngày</label>
            </div>
          </div>
          <div class="col-md-2">
            <div class="form-floating">
              <input id="ln-period" type="number" min="1" max="12" class="form-control text-end" formControlName="interestPeriodMonths" placeholder="x" [class.is-invalid]="bad('interestPeriodMonths')" />
              <label for="ln-period">Kỳ trả lãi (tháng)</label>
            </div>
          </div>
          <div class="col-md-2">
            <div class="form-floating">
              <select id="ln-mode" class="form-select" formControlName="principalMode">
                @for (m of modes; track m) {
                  <option [value]="m">{{ modeLabels[m] }}</option>
                }
              </select>
              <label for="ln-mode">Trả gốc</label>
            </div>
          </div>
        </div>
        @if (error(); as message) {
          <div class="alert alert-danger mb-0 mt-3" role="alert">{{ message }}</div>
        }
      </form>
      <ng-container modal-footer>
        <button type="button" class="btn btn-light" (click)="closed.emit()">Hủy</button>
        <button type="submit" form="loan-form" class="btn btn-secondary" [disabled]="saving()">Lưu</button>
      </ng-container>
    </app-modal>
  `,
})
export class LoanEditorDialog {
  private readonly api = inject(CustomerApiService);

  readonly open = input.required<boolean>();
  readonly customerId = input.required<number>();
  readonly loan = input<Loan | null>(null);
  readonly closed = output<void>();
  readonly saved = output<Loan>();

  protected readonly modes = Object.keys(PRINCIPAL_MODE_LABELS) as PrincipalMode[];
  protected readonly modeLabels = PRINCIPAL_MODE_LABELS;
  protected readonly saving = signal(false);
  protected readonly submitted = signal(false);
  protected readonly error = signal<string | null>(null);

  protected readonly form = inject(NonNullableFormBuilder).group({
    contractCode: ['', [Validators.required, Validators.pattern(/^[A-Za-z0-9./_-]{1,40}$/)]],
    currency: ['USD', [Validators.required, Validators.pattern(/^[A-Za-z]{3}$/)]],
    outstanding: ['', [Validators.required]],
    ratePct: ['', [Validators.required]],
    dayBasis: [365],
    disbursementDate: ['', [Validators.required]],
    maturityDate: ['', [Validators.required]],
    interestPeriodMonths: [1, [Validators.required, Validators.min(1), Validators.max(12)]],
    principalMode: ['BULLET' as PrincipalMode],
  });

  constructor() {
    effect(() => {
      if (!this.open()) {
        return;
      }
      const l = this.loan();
      this.error.set(null);
      this.submitted.set(false);
      this.form.reset({
        contractCode: l?.contractCode ?? '',
        currency: l?.currency ?? 'USD',
        outstanding: l?.outstanding ?? '',
        ratePct: l?.ratePct ?? '',
        dayBasis: l?.dayBasis ?? 365,
        disbursementDate: l?.disbursementDate ?? '',
        maturityDate: l?.maturityDate ?? '',
        interestPeriodMonths: l?.interestPeriodMonths ?? 1,
        principalMode: l?.principalMode ?? 'BULLET',
      });
    });
  }

  protected bad(name: keyof typeof this.form.controls): boolean {
    const c = this.form.controls[name];
    const v = this.form.getRawValue();
    if (name === 'outstanding' || name === 'ratePct') {
      const s = normalizeDecimalInput(c.value as string);
      if (s !== '' && !(name === 'outstanding' ? AMOUNT_PATTERN : PCT_PATTERN).test(s)) {
        return true;
      }
    }
    if (!this.submitted()) {
      return false;
    }
    if (name === 'maturityDate' && v.disbursementDate !== '' && v.maturityDate !== '' && v.maturityDate <= v.disbursementDate) {
      return true;
    }
    return c.invalid;
  }

  protected submit(): void {
    this.submitted.set(true);
    const names = Object.keys(this.form.controls) as (keyof typeof this.form.controls)[];
    if (names.some((n) => this.bad(n)) || this.saving()) {
      this.error.set('Kiểm tra lại các ô tô đỏ.');
      return;
    }
    const v = this.form.getRawValue();
    const body: LoanRequest = {
      ...v,
      contractCode: v.contractCode.trim(),
      currency: v.currency.trim().toUpperCase(),
      outstanding: normalizeDecimalInput(v.outstanding) as Loan['outstanding'],
      ratePct: normalizeDecimalInput(v.ratePct) as Loan['ratePct'],
    };
    const current = this.loan();
    this.saving.set(true);
    this.error.set(null);
    const request$ = current
      ? this.api.updateLoan(current.id, { ...body, version: current.version })
      : this.api.createLoan(this.customerId(), body);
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
