import { DatePipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed, toObservable } from '@angular/core/rxjs-interop';
import { Router, RouterLink } from '@angular/router';
import { catchError, map, of, startWith, switchMap } from 'rxjs';

import { toApiError } from '../../core/http/api-error';
import { formatDecimalVi, formatIsoDateVi } from '../../shared/decimal-string';
import { Pagination } from '../../shared/ui/pagination';
import { Page } from '../admin/admin-api.service';
import { GapCurveApiService, GapCurveSummary } from './gap-curve-api.service';

type State = { status: 'loading' } | { status: 'ok'; page: Page<GapCurveSummary> } | { status: 'error'; message: string };

@Component({
  selector: 'app-gap-history-page',
  imports: [DatePipe, RouterLink, Pagination],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="card">
      <div class="card-body">
        <div class="d-flex flex-wrap align-items-center justify-content-between gap-2 mb-3">
          <div>
            <h4 class="mb-0">Lịch sử gap lãi suất</h4>
            <small class="text-muted">Các phiên đường cong gap USD/VND đã cập nhật, mới nhất trước</small>
          </div>
          <a routerLink="/gap-curve" class="btn btn-light"><i class="ti ti-arrow-left me-1" aria-hidden="true"></i>Về bảng hiện tại</a>
        </div>
        @switch (state().status) {
          @case ('loading') {
            <div class="text-center py-5 text-muted"><span class="spinner-border spinner-border-sm me-2" aria-hidden="true"></span>Đang tải…</div>
          }
          @case ('error') {
            <div class="alert alert-danger" role="alert">{{ errorMessage() }}</div>
          }
          @case ('ok') {
            @let result = pageData()!;
            @if (result.items.length === 0) {
              <div class="text-center py-5 rounded bg-light-primary"><p class="mb-0">Chưa có phiên nào.</p></div>
            } @else {
              <div class="table-responsive">
                <table class="table table-hover table-users mb-3">
                  <thead>
                    <tr>
                      <th scope="col">Ngày dữ liệu</th>
                      <th scope="col" class="text-end">Spot mua</th>
                      <th scope="col" class="text-end">Spot bán</th>
                      <th scope="col">Cập nhật bởi</th>
                      <th scope="col">Thời gian</th>
                      <th scope="col"></th>
                    </tr>
                  </thead>
                  <tbody>
                    @for (v of result.items; track v.id; let first = $first) {
                      <tr role="link" tabindex="0" style="cursor: pointer" (click)="open(v.id)" (keydown.enter)="open(v.id)">
                        <td class="fw-medium">
                          {{ fmtDate(v.dataDate) }}
                          @if (first && result.page === 0) {
                            <span class="badge bg-light-success ms-1">Đang hiệu lực</span>
                          }
                        </td>
                        <td class="text-end font-monospace">{{ fmt(v.spotBuy) }}</td>
                        <td class="text-end font-monospace">{{ fmt(v.spotSell) }}</td>
                        <td>&#64;{{ v.createdBy }}</td>
                        <td>{{ v.createdTime | date: 'dd/MM/yyyy HH:mm:ss' }}</td>
                        <td class="text-end"><i class="ti ti-chevron-right text-muted" aria-hidden="true"></i></td>
                      </tr>
                    }
                  </tbody>
                </table>
              </div>
            }
            <app-pagination [page]="result.page" [size]="result.size" [total]="result.totalItems" (pageChange)="page.set($event)" />
          }
        }
      </div>
    </div>
  `,
})
export class GapHistoryPage {
  private readonly api = inject(GapCurveApiService);
  private readonly router = inject(Router);

  protected readonly fmt = formatDecimalVi;
  protected readonly fmtDate = formatIsoDateVi;
  protected readonly page = signal(0);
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
    toObservable(this.page)
      .pipe(
        switchMap((p) =>
          this.api.history(p, 20).pipe(
            map((page): State => ({ status: 'ok', page })),
            catchError((err: HttpErrorResponse) => of<State>({ status: 'error', message: toApiError(err).detail })),
            startWith<State>({ status: 'loading' }),
          ),
        ),
        takeUntilDestroyed(),
      )
      .subscribe((s) => this.state.set(s));
  }

  protected open(id: number): void {
    void this.router.navigate(['/gap-curve/history', id]);
  }
}
