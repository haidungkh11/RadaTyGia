import { ChangeDetectionStrategy, Component, input } from '@angular/core';

import { ImportReport } from './data-api.service';

/** Per-sheet check result of a workbook import (spec 15.2 "Kết quả kiểm tra"). */
@Component({
  selector: 'app-import-report',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @let r = report();
    <div class="d-flex align-items-center gap-2 mb-2">
      <h6 class="mb-0">Kết quả kiểm tra</h6>
      @if (r.applied) {
        <span class="badge bg-light-success">Đã nạp</span>
      } @else if (r.totalErrors > 0) {
        <span class="badge bg-light-danger">Có lỗi, chưa nạp được ({{ r.totalErrors }} lỗi)</span>
      } @else {
        <span class="badge bg-light-success">Đạt</span>
      }
    </div>
    <div class="table-responsive">
      <table class="table mb-0">
        <thead>
          <tr>
            <th scope="col">Sheet</th>
            <th scope="col">Nội dung</th>
            <th scope="col" class="text-end">Số dòng</th>
            <th scope="col">Kiểm tra</th>
          </tr>
        </thead>
        <tbody>
          @for (s of r.sheets; track s.sheet) {
            <tr>
              <td class="fw-medium">{{ s.sheet }}</td>
              <td>{{ s.label }}</td>
              <td class="text-end">{{ s.status === 'IGNORED' ? '—' : s.rows }}</td>
              <td>
                @switch (s.status) {
                  @case ('OK') {
                    <span class="text-success"><i class="ti ti-check" aria-hidden="true"></i> Đạt</span>
                    @if (s.currentRows !== null && !r.applied) {
                      <small class="text-muted ms-1">— thay {{ s.currentRows }} dòng đang có</small>
                    }
                  }
                  @case ('ERROR') {
                    <span class="text-danger"><i class="ti ti-x" aria-hidden="true"></i> {{ s.errorCount }} lỗi</span>
                    <ul class="small text-danger mb-0 ps-3">
                      @for (e of s.errors; track $index) {
                        <li>{{ e }}</li>
                      }
                      @if (s.errorCount > s.errors.length) {
                        <li>… và {{ s.errorCount - s.errors.length }} lỗi khác</li>
                      }
                    </ul>
                  }
                  @case ('IGNORED') {
                    <span class="text-muted">Bỏ qua</span>
                  }
                }
                @if (s.warnings.length > 0) {
                  <ul class="small text-warning mb-0 ps-3">
                    @for (w of s.warnings; track $index) {
                      <li>{{ w }}</li>
                    }
                  </ul>
                }
              </td>
            </tr>
          }
        </tbody>
      </table>
    </div>
  `,
})
export class ImportReportView {
  readonly report = input.required<ImportReport>();
}

/** Sheets a load would write, for the confirmation text. */
export function loadableSheets(report: ImportReport | null): { label: string; text: string }[] {
  return (report?.sheets ?? [])
    .filter((s) => s.status === 'OK')
    .map((s) => ({
      label: `${s.label} (${s.sheet})`,
      text: `${s.rows} dòng${s.currentRows !== null ? `, thay ${s.currentRows} dòng đang có` : ', thêm mới / cập nhật theo CIF'}`,
    }));
}

export function canApplyReport(report: ImportReport | null): boolean {
  return report !== null && !report.applied && report.totalErrors === 0 && report.sheets.some((s) => s.status === 'OK');
}
