import { DatePipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, effect, inject, input, signal } from '@angular/core';
import { RouterLink } from '@angular/router';

import { toApiError } from '../../core/http/api-error';
import { formatDecimalVi, formatIsoDateVi } from '../../shared/decimal-string';
import { GapCurveApiService, GapCurveDetail } from './gap-curve-api.service';
import { GapTable } from './gap-table';

/** One saved session, read-only, with Δ versus the session before it. */
@Component({
  selector: 'app-gap-version-page',
  imports: [DatePipe, RouterLink, GapTable],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="card">
      <div class="card-body">
        <div class="d-flex flex-wrap align-items-start justify-content-between gap-2 mb-3">
          <div>
            <h4 class="mb-0">Phiên gap lãi suất</h4>
            @if (detail(); as d) {
              <small class="text-muted">
                Ngày {{ fmtDate(d.version.dataDate) }} · spot mua {{ fmt(d.version.spotBuy) }} / bán {{ fmt(d.version.spotSell) }} ·
                &#64;{{ d.version.createdBy }} lúc {{ d.version.createdTime | date: 'dd/MM/yyyy HH:mm' }}
              </small>
              @if (d.effective) {
                <span class="badge bg-light-success ms-1">Đang hiệu lực</span>
              }
            }
          </div>
          <a routerLink="/gap-curve/history" class="btn btn-light"><i class="ti ti-arrow-left me-1" aria-hidden="true"></i>Lịch sử</a>
        </div>
        @if (error(); as e) {
          <div class="alert alert-danger" role="alert">{{ e }}</div>
        } @else if (detail(); as d) {
          <app-gap-table [rows]="d.rows" />
          <p class="small text-muted mt-3 mb-0">
            * Δ so với phiên trước
            @if (d.previous; as p) {
              (ngày {{ fmtDate(p.dataDate) }}, spot {{ fmt(p.spotBuy) }} / {{ fmt(p.spotSell) }})
            } @else {
              — đây là phiên đầu tiên
            }. Từ 30 bp tô đỏ.
          </p>
        } @else {
          <div class="text-center py-5 text-muted"><span class="spinner-border spinner-border-sm me-2" aria-hidden="true"></span>Đang tải…</div>
        }
      </div>
    </div>
  `,
})
export class GapVersionPage {
  private readonly api = inject(GapCurveApiService);

  /** Route param :id (component input binding). */
  readonly id = input.required<string>();

  protected readonly fmt = formatDecimalVi;
  protected readonly fmtDate = formatIsoDateVi;
  protected readonly detail = signal<GapCurveDetail | null>(null);
  protected readonly error = signal<string | null>(null);

  constructor() {
    effect(() => {
      const id = Number.parseInt(this.id(), 10);
      this.detail.set(null);
      this.error.set(null);
      if (!Number.isSafeInteger(id)) {
        this.error.set('Mã phiên không hợp lệ.');
        return;
      }
      this.api.get(id).subscribe({
        next: (d) => this.detail.set(d),
        error: (err: HttpErrorResponse) => this.error.set(toApiError(err).detail),
      });
    });
  }
}
