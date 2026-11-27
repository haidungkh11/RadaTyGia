import { HttpErrorResponse } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, computed, effect, inject, input, output, signal } from '@angular/core';

import { toApiError } from '../../core/http/api-error';
import { Modal } from '../../shared/ui/modal';
import { ToastService } from '../../shared/ui/toast';
import { DataApiService, ImportPath, ImportReport, saveBlob } from './data-api.service';
import { ImportReportView, canApplyReport, loadableSheets } from './import-report';

/**
 * "Cách 2 — Nạp Excel" for a screen that also has manual entry: download the template (data in use), choose an .xlsx,
 * see the per-sheet check, then confirm. One error → nothing is loaded.
 */
@Component({
  selector: 'app-excel-import-dialog',
  imports: [Modal, ImportReportView],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <app-modal [open]="open()" [title]="title()" size="lg" (closed)="close()">
      <p class="mb-2">{{ description() }}</p>
      <div class="alert bg-light-warning border-0 small" role="note">{{ warning() }} Một lỗi bất kỳ thì không nạp phần nào.</div>
      <div class="d-flex flex-wrap gap-2 mb-3">
        <button type="button" class="btn btn-outline-secondary btn-sm" (click)="downloadTemplate()">
          <i class="ti ti-download" aria-hidden="true"></i> Tải file mẫu (dữ liệu đang dùng)
        </button>
        <label class="btn btn-secondary btn-sm mb-0" [for]="inputId">
          <i class="ti ti-file-upload" aria-hidden="true"></i> Chọn file Excel (.xlsx)
        </label>
        <input [id]="inputId" type="file" class="d-none" accept=".xlsx" (change)="onFileSelected($event)" />
        @if (file(); as f) {
          <span class="align-self-center text-muted small">{{ f.name }}</span>
        }
      </div>
      @if (checking()) {
        <div class="text-muted"><span class="spinner-border spinner-border-sm me-2" aria-hidden="true"></span>Đang kiểm tra…</div>
      }
      @if (error(); as e) {
        <div class="alert alert-danger" role="alert">{{ e }}</div>
      }
      @if (report(); as r) {
        <app-import-report [report]="r" />
        @if (canApply()) {
          <div class="mt-3 small">
            <strong>Sẽ nạp:</strong>
            <ul class="mb-0">
              @for (s of loadable(); track s.label) {
                <li>{{ s.label }}: {{ s.text }}</li>
              }
            </ul>
          </div>
        }
      }
      <ng-container modal-footer>
        <button type="button" class="btn btn-light" (click)="close()">{{ report()?.applied ? 'Đóng' : 'Hủy' }}</button>
        @if (!report()?.applied) {
          <button type="button" class="btn btn-secondary" [disabled]="!canApply() || applying()" (click)="apply()">
            @if (applying()) {
              <span class="spinner-border spinner-border-sm me-1" aria-hidden="true"></span>
            }
            Xác nhận nạp
          </button>
        }
      </ng-container>
    </app-modal>
  `,
})
export class ExcelImportDialog {
  private readonly api = inject(DataApiService);
  private readonly toast = inject(ToastService);
  private static nextId = 0;

  readonly open = input.required<boolean>();
  readonly path = input.required<ImportPath>();
  readonly title = input('Nạp Excel');
  readonly description = input('');
  readonly warning = input('Sheet có trong file thay toàn bộ bảng cùng tên.');
  readonly templateName = input('mau_nap.xlsx');
  readonly closed = output<void>();
  readonly applied = output<ImportReport>();

  protected readonly inputId = `excel-import-${ExcelImportDialog.nextId++}`;
  protected readonly file = signal<File | null>(null);
  protected readonly report = signal<ImportReport | null>(null);
  protected readonly checking = signal(false);
  protected readonly applying = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly canApply = computed(() => canApplyReport(this.report()));
  protected readonly loadable = computed(() => loadableSheets(this.report()));

  constructor() {
    effect(() => {
      if (this.open()) {
        this.file.set(null);
        this.report.set(null);
        this.error.set(null);
      }
    });
  }

  protected close(): void {
    this.closed.emit();
  }

  protected downloadTemplate(): void {
    this.api.template(this.path()).subscribe({
      next: (blob) => saveBlob(blob, this.templateName()),
      error: (err: HttpErrorResponse) => this.toast.error(toApiError(err).detail),
    });
  }

  protected onFileSelected(event: Event): void {
    const el = event.target as HTMLInputElement;
    const file = el.files?.[0] ?? null;
    el.value = '';
    this.file.set(file);
    this.report.set(null);
    this.error.set(null);
    if (!file) {
      return;
    }
    this.checking.set(true);
    this.api.validate(this.path(), file).subscribe({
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
    this.api.apply(this.path(), file).subscribe({
      next: (r) => {
        this.applying.set(false);
        this.report.set(r);
        this.toast.success(`Đã nạp ${r.sheets.filter((s) => s.status === 'OK').length} bảng từ ${r.fileName}.`);
        this.applied.emit(r);
      },
      error: (err: HttpErrorResponse) => {
        this.applying.set(false);
        this.error.set(toApiError(err).detail);
      },
    });
  }
}
