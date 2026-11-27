import { HttpErrorResponse } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';

import { toApiError } from '../../core/http/api-error';
import { formatIsoDateVi } from '../../shared/decimal-string';
import { Modal } from '../../shared/ui/modal';
import { ToastService } from '../../shared/ui/toast';
import { DataApiService, ImportReport, TableStatus, saveBlob } from './data-api.service';
import { ImportReportView, canApplyReport, loadableSheets } from './import-report';

/**
 * Nạp dữ liệu (spec 15.2) for the Excel-only tables: nhu cầu dự kiến, giao dịch, lịch sử FX, chính sách, giá niêm
 * yết. Tables with their own screen (khách hàng, nghĩa vụ, khoản vay, ngày nghỉ) are imported on that screen.
 */
@Component({
  selector: 'app-data-import-page',
  imports: [Modal, ImportReportView],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './data-import.page.html',
})
export class DataImportPage {
  private readonly api = inject(DataApiService);
  private readonly toast = inject(ToastService);

  protected readonly status = signal<TableStatus[]>([]);
  protected readonly date = formatIsoDateVi;
  protected readonly file = signal<File | null>(null);
  protected readonly report = signal<ImportReport | null>(null);
  protected readonly checking = signal(false);
  protected readonly applying = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly confirmOpen = signal(false);

  protected readonly canApply = computed(() => canApplyReport(this.report()));
  protected readonly loadable = computed(() => loadableSheets(this.report()));

  constructor() {
    this.loadStatus();
  }

  protected loadStatus(): void {
    this.api.status().subscribe({ next: (s) => this.status.set(s), error: () => this.status.set([]) });
  }

  protected downloadTemplate(): void {
    this.api.template('data-import').subscribe({
      next: (blob) => saveBlob(blob, 'mau_nap_du_lieu.xlsx'),
      error: (err: HttpErrorResponse) => this.toast.error(toApiError(err).detail),
    });
  }

  protected onFileSelected(event: Event): void {
    const input = event.target as HTMLInputElement;
    const file = input.files?.[0] ?? null;
    input.value = '';
    this.file.set(file);
    this.report.set(null);
    this.error.set(null);
    if (!file) {
      return;
    }
    this.checking.set(true);
    this.api.validate('data-import', file).subscribe({
      next: (r) => {
        this.report.set(r);
        this.checking.set(false);
      },
      error: (err: HttpErrorResponse) => {
        this.error.set(toApiError(err).detail);
        this.checking.set(false);
      },
    });
  }

  protected apply(): void {
    const file = this.file();
    if (!file || this.applying()) {
      return;
    }
    this.applying.set(true);
    this.api.apply('data-import', file).subscribe({
      next: (r) => {
        this.applying.set(false);
        this.confirmOpen.set(false);
        this.report.set(r);
        this.toast.success(`Đã nạp ${r.sheets.filter((s) => s.status === 'OK').length} bảng từ ${r.fileName}.`);
        this.loadStatus();
      },
      error: (err: HttpErrorResponse) => {
        this.applying.set(false);
        this.confirmOpen.set(false);
        this.error.set(toApiError(err).detail);
      },
    });
  }
}
