import { HttpErrorResponse } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, effect, inject, input, output, signal } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';

import { toApiError } from '../../core/http/api-error';
import { Modal } from '../../shared/ui/modal';
import {
  AMOUNT_PATTERN,
  CustomerApiService,
  DIRECTION_LABELS,
  Direction,
  OBLIGATION_TYPE_LABELS,
  Obligation,
  ObligationRequest,
  ObligationType,
  PCT_PATTERN,
  RATE_PATTERN,
  normalizeDecimalInput,
} from './customer-api.service';

const DECIMAL_FIELDS = {
  amount: AMOUNT_PATTERN,
  upasRatePct: PCT_PATTERN,
  issueRate: RATE_PATTERN,
  issueForwardRate: RATE_PATTERN,
  planRate: RATE_PATTERN,
} as const;
type DecimalField = keyof typeof DECIMAL_FIELDS;

/** Create / edit a trade obligation (nghia_vu_tttm). UPAS needs the UPAS rate and financed days. */
@Component({
  selector: 'app-obligation-editor-dialog',
  imports: [ReactiveFormsModule, Modal],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <app-modal [open]="open()" [title]="obligation() ? 'Cập nhật nghĩa vụ' : 'Thêm nghĩa vụ TTTM'" size="lg" (closed)="closed.emit()">
      <form [formGroup]="form" (ngSubmit)="submit()" id="obligation-form" novalidate>
        <div class="row g-2">
          <div class="col-md-4">
            <div class="form-floating">
              <input id="ob-code" class="form-control text-uppercase" formControlName="code" placeholder="x" [class.is-invalid]="bad('code')" />
              <label for="ob-code">Mã khoản (chứng từ)</label>
              <div class="invalid-feedback">1–40 ký tự: chữ, số, . / _ -</div>
            </div>
          </div>
          <div class="col-md-4">
            <div class="form-floating">
              <select id="ob-type" class="form-select" formControlName="type">
                @for (t of types; track t) {
                  <option [value]="t">{{ typeLabels[t] }}</option>
                }
              </select>
              <label for="ob-type">Loại</label>
            </div>
          </div>
          <div class="col-md-4">
            <div class="form-floating">
              <select id="ob-direction" class="form-select" formControlName="direction">
                @for (d of directions; track d) {
                  <option [value]="d">{{ directionLabels[d] }}</option>
                }
              </select>
              <label for="ob-direction">Chiều</label>
            </div>
          </div>
          <div class="col-md-3">
            <div class="form-floating">
              <input id="ob-ccy" class="form-control text-uppercase" formControlName="currency" maxlength="3" placeholder="x" [class.is-invalid]="bad('currency')" />
              <label for="ob-ccy">Ngoại tệ</label>
              <div class="invalid-feedback">3 chữ cái, khác VND.</div>
            </div>
          </div>
          <div class="col-md-3">
            <div class="form-floating">
              <input id="ob-amount" class="form-control text-end" formControlName="amount" inputmode="decimal" placeholder="x" [class.is-invalid]="bad('amount')" />
              <label for="ob-amount">Số tiền</label>
              <div class="invalid-feedback">Số dương, tối đa 2 chữ số thập phân.</div>
            </div>
          </div>
          <div class="col-md-3">
            <div class="form-floating">
              <input id="ob-issue" type="date" class="form-control" formControlName="issueDate" [class.is-invalid]="bad('issueDate')" />
              <label for="ob-issue">Ngày phát sinh</label>
            </div>
          </div>
          <div class="col-md-3">
            <div class="form-floating">
              <input id="ob-pay" type="date" class="form-control" formControlName="paymentDate" [class.is-invalid]="bad('paymentDate')" />
              <label for="ob-pay">Ngày thanh toán</label>
            </div>
          </div>
          @if (isUpas()) {
            <div class="col-md-6">
              <div class="form-floating">
                <input id="ob-upas-rate" class="form-control text-end" formControlName="upasRatePct" inputmode="decimal" placeholder="x" [class.is-invalid]="bad('upasRatePct')" />
                <label for="ob-upas-rate">Lãi UPAS (%/năm)</label>
                <div class="invalid-feedback">Bắt buộc với UPAS; tối đa 4 chữ số thập phân.</div>
              </div>
            </div>
            <div class="col-md-6">
              <div class="form-floating">
                <input id="ob-upas-days" type="number" min="1" max="3650" class="form-control text-end" formControlName="financedDays" placeholder="x" [class.is-invalid]="bad('financedDays')" />
                <label for="ob-upas-days">Số ngày tài trợ</label>
                <div class="invalid-feedback">Bắt buộc với UPAS (1–3650).</div>
              </div>
            </div>
          }
          <div class="col-md-6">
            <div class="form-floating">
              <input id="ob-cp" class="form-control" formControlName="counterparty" maxlength="200" placeholder="x" />
              <label for="ob-cp">Đối tác (in trên bản chào)</label>
            </div>
          </div>
          <div class="col-md-6">
            <div class="form-floating">
              <input id="ob-contract" class="form-control" formControlName="linkedContract" maxlength="40" placeholder="x" />
              <label for="ob-contract">Hợp đồng liên kết</label>
            </div>
          </div>
          <div class="col-md-4">
            <div class="form-floating">
              <input id="ob-s0" class="form-control text-end" formControlName="issueRate" inputmode="decimal" placeholder="x" [class.is-invalid]="bad('issueRate')" />
              <label for="ob-s0">Tỷ giá ngày phát hành S₀</label>
              <div class="invalid-feedback">Số dương, tối đa 6 chữ số thập phân.</div>
            </div>
          </div>
          <div class="col-md-4">
            <div class="form-floating">
              <input id="ob-f0" class="form-control text-end" formControlName="issueForwardRate" inputmode="decimal" placeholder="x" [class.is-invalid]="bad('issueForwardRate')" />
              <label for="ob-f0">Kỳ hạn tại ngày phát hành F₀</label>
              <div class="invalid-feedback">Số dương, tối đa 6 chữ số thập phân.</div>
            </div>
          </div>
          <div class="col-md-4">
            <div class="form-floating">
              <input id="ob-plan" class="form-control text-end" formControlName="planRate" inputmode="decimal" placeholder="x" [class.is-invalid]="bad('planRate')" />
              <label for="ob-plan">Tỷ giá kế hoạch</label>
              <div class="invalid-feedback">Số dương, tối đa 6 chữ số thập phân.</div>
            </div>
          </div>
        </div>
        <p class="text-muted small mt-2 mb-0">S₀ nhập tay được ưu tiên hơn tra bảng giá niêm yết. Để trống nếu chưa có.</p>
        @if (error(); as message) {
          <div class="alert alert-danger mb-0 mt-3" role="alert">{{ message }}</div>
        }
      </form>
      <ng-container modal-footer>
        <button type="button" class="btn btn-light" (click)="closed.emit()">Hủy</button>
        <button type="submit" form="obligation-form" class="btn btn-secondary" [disabled]="saving()">Lưu</button>
      </ng-container>
    </app-modal>
  `,
})
export class ObligationEditorDialog {
  private readonly api = inject(CustomerApiService);

  readonly open = input.required<boolean>();
  readonly customerId = input.required<number>();
  readonly obligation = input<Obligation | null>(null);
  readonly closed = output<void>();
  readonly saved = output<Obligation>();

  protected readonly types = Object.keys(OBLIGATION_TYPE_LABELS) as ObligationType[];
  protected readonly typeLabels = OBLIGATION_TYPE_LABELS;
  protected readonly directions = Object.keys(DIRECTION_LABELS) as Direction[];
  protected readonly directionLabels = DIRECTION_LABELS;
  protected readonly saving = signal(false);
  protected readonly submitted = signal(false);
  protected readonly error = signal<string | null>(null);

  protected readonly form = inject(NonNullableFormBuilder).group({
    code: ['', [Validators.required, Validators.pattern(/^[A-Za-z0-9./_-]{1,40}$/)]],
    type: ['IL' as ObligationType],
    direction: ['PAY' as Direction],
    currency: ['USD', [Validators.required, Validators.pattern(/^[A-Za-z]{3}$/)]],
    amount: ['', [Validators.required]],
    issueDate: ['', [Validators.required]],
    paymentDate: ['', [Validators.required]],
    upasRatePct: [''],
    financedDays: [null as number | null],
    counterparty: [''],
    linkedContract: [''],
    issueRate: [''],
    issueForwardRate: [''],
    planRate: [''],
  });
  private readonly typeValue = toSignal(this.form.controls.type.valueChanges, { initialValue: 'IL' as ObligationType });
  protected readonly isUpas = () => this.typeValue() === 'UPAS';

  constructor() {
    effect(() => {
      if (!this.open()) {
        return;
      }
      const o = this.obligation();
      this.error.set(null);
      this.submitted.set(false);
      this.form.reset({
        code: o?.code ?? '',
        type: o?.type ?? 'IL',
        direction: o?.direction ?? 'PAY',
        currency: o?.currency ?? 'USD',
        amount: o?.amount ?? '',
        issueDate: o?.issueDate ?? '',
        paymentDate: o?.paymentDate ?? '',
        upasRatePct: o?.upasRatePct ?? '',
        financedDays: o?.financedDays ?? null,
        counterparty: o?.counterparty ?? '',
        linkedContract: o?.linkedContract ?? '',
        issueRate: o?.issueRate ?? '',
        issueForwardRate: o?.issueForwardRate ?? '',
        planRate: o?.planRate ?? '',
      });
    });
  }

  /** Malformed values are red immediately; empty required ones only after submit. */
  protected bad(name: keyof typeof this.form.controls): boolean {
    const c = this.form.controls[name];
    if (name in DECIMAL_FIELDS) {
      const v = normalizeDecimalInput(c.value as string);
      if (v !== '' && !DECIMAL_FIELDS[name as DecimalField].test(v)) {
        return true;
      }
    }
    if (name === 'currency' && String(c.value).toUpperCase() === 'VND') {
      return true;
    }
    if (!this.submitted()) {
      return false;
    }
    if (this.isUpas() && name === 'upasRatePct') {
      return normalizeDecimalInput(c.value as string) === '';
    }
    if (this.isUpas() && name === 'financedDays') {
      const d = c.value as number | null;
      return d === null || d < 1 || d > 3650;
    }
    if (name === 'paymentDate') {
      const v = this.form.getRawValue();
      return c.invalid || (v.issueDate !== '' && v.paymentDate !== '' && v.paymentDate < v.issueDate);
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
    const opt = (s: string) => (normalizeDecimalInput(s) === '' ? null : normalizeDecimalInput(s));
    const text = (s: string) => (s.trim() === '' ? null : s.trim());
    const upas = v.type === 'UPAS';
    const body: ObligationRequest = {
      code: v.code.trim(),
      type: v.type,
      direction: v.direction,
      currency: v.currency.trim().toUpperCase(),
      amount: normalizeDecimalInput(v.amount),
      issueDate: v.issueDate,
      paymentDate: v.paymentDate,
      upasRatePct: upas ? opt(v.upasRatePct) : null,
      financedDays: upas ? v.financedDays : null,
      linkedContract: text(v.linkedContract),
      counterparty: text(v.counterparty),
      issueRate: opt(v.issueRate),
      issueForwardRate: opt(v.issueForwardRate),
      planRate: opt(v.planRate),
    };
    const current = this.obligation();
    this.saving.set(true);
    this.error.set(null);
    const request$ = current
      ? this.api.updateObligation(current.id, { ...body, version: current.version })
      : this.api.createObligation(this.customerId(), body);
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
