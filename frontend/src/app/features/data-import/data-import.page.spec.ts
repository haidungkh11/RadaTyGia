import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { ImportReport } from './data-api.service';
import { DataImportPage } from './data-import.page';

const STATUS = [
  { sheet: 'giao_dich', label: 'Giao dịch đã chốt', rows: 0, fromDate: null, toDate: null },
  { sheet: 'lich_su_ty_gia', label: 'Tỷ giá niêm yết USD/VND', rows: 2, fromDate: '2026-09-29', toDate: '2026-10-01' },
  { sheet: 'lich_su_ty_gia_eur', label: 'Tỷ giá niêm yết EUR/VND', rows: 0, fromDate: null, toDate: null },
];

function report(errors: number): ImportReport {
  return {
    fileName: 'du_lieu.xlsx',
    totalErrors: errors,
    applied: false,
    sheets: [
      {
        sheet: 'nghia_vu_tttm', label: 'Nghĩa vụ TTTM', rows: 3, status: errors > 0 ? 'ERROR' : 'OK', errorCount: errors,
        errors: errors > 0 ? ['Dòng 3, cột cif: khách hàng KH-X chưa có'] : [], warnings: [], currentRows: 2,
      },
      { sheet: 'tham_so', label: 'Tham số: chưa hỗ trợ', rows: 4, status: 'IGNORED', errorCount: 0, errors: [], warnings: [], currentRows: null },
    ],
  };
}

describe('DataImportPage', () => {
  let backend: HttpTestingController;

  async function setup() {
    await TestBed.configureTestingModule({
      imports: [DataImportPage],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();
    backend = TestBed.inject(HttpTestingController);
    const fixture = TestBed.createComponent(DataImportPage);
    backend.expectOne('/api/v1/data-import/status').flush(STATUS);
    await fixture.whenStable();
    return fixture;
  }

  function choose(el: HTMLElement): void {
    const input = el.querySelector<HTMLInputElement>('#import-file')!;
    const file = new File(['x'], 'du_lieu.xlsx');
    Object.defineProperty(input, 'files', { value: [file], configurable: true });
    input.dispatchEvent(new Event('change'));
  }

  afterEach(() => backend.verify());

  it('shows the date range of listed rates and flags an empty series', async () => {
    const el = (await setup()).nativeElement as HTMLElement;
    const rows = Array.from(el.querySelectorAll('tbody tr')).map((r) => r.textContent ?? '');
    expect(rows.find((r) => r.includes('USD/VND'))).toContain('29/09/2026 → 01/10/2026');
    expect(rows.find((r) => r.includes('EUR/VND'))).toContain('S₀ phải nhập tay');
    expect(rows.find((r) => r.includes('Giao dịch'))).not.toContain('→');
  });

  it('blocks loading when the check finds errors and lists them', async () => {
    const fixture = await setup();
    const el = fixture.nativeElement as HTMLElement;
    choose(el);
    backend.expectOne('/api/v1/data-import/validate').flush(report(1));
    await fixture.whenStable();
    expect(el.textContent).toContain('Có lỗi, chưa nạp được');
    expect(el.textContent).toContain('Dòng 3, cột cif');
    const load = Array.from(el.querySelectorAll('button')).find((b) => b.textContent?.includes('Nạp dữ liệu'))!;
    expect(load.disabled).toBe(true);
  });

  it('loads a valid file after confirmation and refreshes the status', async () => {
    const fixture = await setup();
    const el = fixture.nativeElement as HTMLElement;
    choose(el);
    backend.expectOne('/api/v1/data-import/validate').flush(report(0));
    await fixture.whenStable();
    expect(el.textContent).toContain('thay 2 dòng đang có');
    Array.from(el.querySelectorAll('button')).find((b) => b.textContent?.includes('Nạp dữ liệu'))!.click();
    await fixture.whenStable();
    Array.from(el.querySelectorAll('button')).find((b) => b.textContent?.includes('Xác nhận nạp'))!.click();
    backend.expectOne((r) => r.url === '/api/v1/data-import' && r.method === 'POST').flush({ ...report(0), applied: true });
    backend.expectOne('/api/v1/data-import/status').flush(STATUS);
    await fixture.whenStable();
    expect(el.textContent).toContain('Đã nạp');
  });
});
