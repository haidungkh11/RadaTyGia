import { HttpErrorResponse } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';

import { toApiError } from '../../core/http/api-error';
import { formatIsoDateVi } from '../../shared/decimal-string';
import { ToastService } from '../../shared/ui/toast';
import { DataApiService, Holiday, Market } from './data-api.service';
import { ExcelImportDialog } from './excel-import.dialog';

const WEEKDAYS = ['CN', 'T2', 'T3', 'T4', 'T5', 'T6', 'T7'];

/** Ngày nghỉ thị trường VN / US (dùng tính ngày giao ngay = ngày dữ liệu + 2 ngày làm việc). */
@Component({
  selector: 'app-holidays-page',
  imports: [ReactiveFormsModule, ExcelImportDialog],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="card">
      <div class="card-body">
        <div class="d-flex flex-wrap align-items-center justify-content-between gap-2 mb-3">
          <div>
            <h4 class="mb-0">Ngày nghỉ thị trường</h4>
            <small class="text-muted">Ngày làm việc = không phải Thứ 7, Chủ nhật, ngày nghỉ VN, ngày nghỉ US</small>
          </div>
          <div class="d-flex flex-wrap gap-2 align-items-center">
          <button type="button" class="btn btn-outline-secondary d-inline-flex align-items-center gap-1" (click)="importOpen.set(true)">
            <i class="ti ti-file-spreadsheet" aria-hidden="true"></i> Nạp Excel
          </button>
          <div class="input-group" style="max-width: 14rem">
            <button type="button" class="btn btn-outline-secondary" aria-label="Năm trước" (click)="setYear(year() - 1)">
              <i class="ti ti-chevron-left" aria-hidden="true"></i>
            </button>
            <span class="input-group-text bg-white flex-grow-1 justify-content-center fw-medium">Năm {{ year() }}</span>
            <button type="button" class="btn btn-outline-secondary" aria-label="Năm sau" (click)="setYear(year() + 1)">
              <i class="ti ti-chevron-right" aria-hidden="true"></i>
            </button>
          </div>
          </div>
        </div>

        <form [formGroup]="form" (ngSubmit)="add()" class="row g-2 align-items-end mb-3" novalidate>
          <div class="col-sm-3">
            <label for="hd-date" class="form-label small">Ngày</label>
            <input id="hd-date" type="date" class="form-control" formControlName="date" [class.is-invalid]="submitted() && form.controls.date.invalid" />
          </div>
          <div class="col-sm-2">
            <label for="hd-market" class="form-label small">Thị trường</label>
            <select id="hd-market" class="form-select" formControlName="market">
              <option value="VN">VN</option>
              <option value="US">US</option>
            </select>
          </div>
          <div class="col-sm-5">
            <label for="hd-note" class="form-label small">Ghi chú</label>
            <input id="hd-note" class="form-control" formControlName="note" maxlength="200" placeholder="Ví dụ: Quốc khánh" />
          </div>
          <div class="col-sm-2 d-grid">
            <button type="submit" class="btn btn-secondary" [disabled]="saving()"><i class="ti ti-plus" aria-hidden="true"></i> Thêm</button>
          </div>
        </form>
        @if (error(); as e) {
          <div class="alert alert-danger" role="alert">{{ e }}</div>
        }

        @if (items().length === 0) {
          <div class="text-center py-4 rounded bg-light-primary">
            <p class="mb-0">Chưa có ngày nghỉ năm {{ year() }}. Thêm ở trên hoặc dùng nút Nạp Excel.</p>
          </div>
        } @else {
          <div class="table-responsive">
            <table class="table table-hover mb-0">
              <thead>
                <tr><th scope="col">Ngày</th><th scope="col">Thị trường</th><th scope="col">Ghi chú</th><th scope="col" class="text-end">Xóa</th></tr>
              </thead>
              <tbody>
                @for (h of items(); track h.id) {
                  <tr>
                    <td>{{ weekday(h.date) }}, {{ date(h.date) }}</td>
                    <td><span class="badge" [class]="h.market === 'VN' ? 'bg-light-danger' : 'bg-light-primary'">{{ h.market }}</span></td>
                    <td>{{ h.note ?? '' }}</td>
                    <td class="text-end">
                      <button type="button" class="btn btn-icon bg-light-danger" title="Xóa" [attr.aria-label]="'Xóa ngày nghỉ ' + h.date + ' ' + h.market"
                        (click)="remove(h)">
                        <i class="ti ti-trash" aria-hidden="true"></i>
                      </button>
                    </td>
                  </tr>
                }
              </tbody>
            </table>
          </div>
        }
      </div>
    </div>
    <app-excel-import-dialog [open]="importOpen()" path="holidays/import" title="Nạp Excel ngày nghỉ"
      templateName="mau_ngay_nghi.xlsx" description="Sheet ngay_nghi: ngay, thi_truong (VN | US), ghi_chu."
      warning="Sheet ngay_nghi sẽ thay toàn bộ ngày nghỉ đang có (mọi năm)."
      (closed)="importOpen.set(false)" (applied)="load()" />
  `,
})
export class HolidaysPage {
  private readonly api = inject(DataApiService);
  private readonly toast = inject(ToastService);

  protected readonly date = formatIsoDateVi;
  protected readonly year = signal(new Date().getFullYear());
  protected readonly items = signal<Holiday[]>([]);
  protected readonly saving = signal(false);
  protected readonly submitted = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly importOpen = signal(false);

  protected readonly form = inject(NonNullableFormBuilder).group({
    date: ['', [Validators.required]],
    market: ['VN' as Market],
    note: [''],
  });

  constructor() {
    this.load();
  }

  protected setYear(y: number): void {
    this.year.set(y);
    this.load();
  }

  protected weekday(iso: string): string {
    const [y, m, d] = iso.split('-').map((p) => Number.parseInt(p, 10));
    return WEEKDAYS[new Date(Date.UTC(y, m - 1, d)).getUTCDay()];
  }

  protected load(): void {
    this.error.set(null);
    this.api.holidays(this.year()).subscribe({
      next: (list) => this.items.set(list),
      error: (err: HttpErrorResponse) => this.error.set(toApiError(err).detail),
    });
  }

  protected add(): void {
    this.submitted.set(true);
    if (this.form.invalid || this.saving()) {
      return;
    }
    const v = this.form.getRawValue();
    this.saving.set(true);
    this.error.set(null);
    this.api.createHoliday({ date: v.date, market: v.market, note: v.note.trim() === '' ? null : v.note.trim() }).subscribe({
      next: (h) => {
        this.saving.set(false);
        this.submitted.set(false);
        this.form.reset({ date: '', market: v.market, note: '' });
        this.toast.success(`Đã thêm ngày nghỉ ${formatIsoDateVi(h.date)} (${h.market}).`);
        const y = Number.parseInt(h.date.slice(0, 4), 10);
        if (y === this.year()) {
          this.load();
        } else {
          this.setYear(y);
        }
      },
      error: (err: HttpErrorResponse) => {
        this.saving.set(false);
        this.error.set(toApiError(err).detail);
      },
    });
  }

  protected remove(h: Holiday): void {
    this.api.deleteHoliday(h.id).subscribe({
      next: () => {
        this.toast.success(`Đã xóa ngày nghỉ ${formatIsoDateVi(h.date)} (${h.market}).`);
        this.load();
      },
      error: (err: HttpErrorResponse) => this.error.set(toApiError(err).detail),
    });
  }
}
