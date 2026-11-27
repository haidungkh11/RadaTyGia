import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';

import { API_BASE_URL } from '../../core/api-config';

export type Market = 'VN' | 'US';

export interface Holiday {
  id: number;
  date: string;
  market: Market;
  note: string | null;
}

export type SheetStatus = 'OK' | 'ERROR' | 'IGNORED';

export interface SheetReport {
  sheet: string;
  label: string;
  rows: number;
  status: SheetStatus;
  errorCount: number;
  errors: string[];
  warnings: string[];
  /** Rows a load would replace; null for upserted (khach_hang) or ignored sheets. */
  currentRows: number | null;
}

export interface ImportReport {
  fileName: string;
  sheets: SheetReport[];
  totalErrors: number;
  applied: boolean;
}

export interface TableStatus {
  sheet: string;
  label: string;
  rows: number;
  /** First / last date loaded, for date series (listed rates); null otherwise or when empty. */
  fromDate?: string | null;
  toDate?: string | null;
}

/**
 * Import endpoints per screen (user decision 2026-11-26): tables with a manual-entry screen are imported there.
 * `data-import` = Excel-only tables, `customers/import` = khach_hang + nghia_vu_tttm + khoan_vay,
 * `holidays/import` = ngay_nghi, `branches/import` = chi_nhanh (upsert by ma_cn, never deletes).
 */
export type ImportPath = 'data-import' | 'customers/import' | 'holidays/import' | 'branches/import';

/** Reference data (holidays) and workbook imports. */
@Injectable({ providedIn: 'root' })
export class DataApiService {
  private readonly http = inject(HttpClient);
  private readonly base = inject(API_BASE_URL);

  holidays(year: number): Observable<Holiday[]> {
    return this.http.get<Holiday[]>(`${this.base}/holidays`, { params: { year } });
  }

  createHoliday(body: { date: string; market: Market; note: string | null }): Observable<Holiday> {
    return this.http.post<Holiday>(`${this.base}/holidays`, body);
  }

  deleteHoliday(id: number): Observable<void> {
    return this.http.delete<void>(`${this.base}/holidays/${id}`);
  }

  validate(path: ImportPath, file: File): Observable<ImportReport> {
    return this.http.post<ImportReport>(`${this.base}/${path}/validate`, this.form(file));
  }

  apply(path: ImportPath, file: File): Observable<ImportReport> {
    return this.http.post<ImportReport>(`${this.base}/${path}`, this.form(file));
  }

  template(path: ImportPath): Observable<Blob> {
    return this.http.get(`${this.base}/${path}/template`, { responseType: 'blob' });
  }

  status(): Observable<TableStatus[]> {
    return this.http.get<TableStatus[]>(`${this.base}/data-import/status`);
  }

  private form(file: File): FormData {
    const form = new FormData();
    form.append('file', file, file.name);
    return form;
  }
}

/** Saves a downloaded blob under the given file name. */
export function saveBlob(blob: Blob, fileName: string): void {
  const url = URL.createObjectURL(blob);
  const a = document.createElement('a');
  a.href = url;
  a.download = fileName;
  a.click();
  URL.revokeObjectURL(url);
}
