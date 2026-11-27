import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { FormControl, FormGroup } from '@angular/forms';
import { provideRouter } from '@angular/router';

import { AuthResponse, Permission } from '../../core/auth/auth.models';
import { AuthService } from '../../core/auth/auth.service';
import { CostPrice } from './cost-price-api.service';
import { priceRules } from './cost-price-editor.dialog';
import { CostPricesPage } from './cost-prices.page';

const rows: CostPrice[] = [
  {
    id: 1, baseCurrency: 'USD', quoteCurrency: 'VND', dataDate: '2026-11-25',
    bankBuyPrice: '25350.500000' as CostPrice['bankBuyPrice'], bankSellPrice: '25700.000000' as CostPrice['bankSellPrice'],
    createdTime: '2026-11-25T02:00:00Z', createdBy: 'admin', modifiedTime: '2026-11-25T03:00:00Z', modifiedBy: 'tsc2', version: 1,
  },
  {
    id: 2, baseCurrency: 'JPY', quoteCurrency: 'VND', dataDate: '2026-11-24',
    bankBuyPrice: '165.250000' as CostPrice['bankBuyPrice'], bankSellPrice: '170.100000' as CostPrice['bankSellPrice'],
    createdTime: '2026-11-24T02:00:00Z', createdBy: 'admin', modifiedTime: '2026-11-24T02:00:00Z', modifiedBy: 'admin', version: 0,
  },
];

describe('CostPricesPage', () => {
  let backend: HttpTestingController;

  async function setup(permissions: Permission[]) {
    await TestBed.configureTestingModule({
      imports: [CostPricesPage],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();
    backend = TestBed.inject(HttpTestingController);
    TestBed.inject(AuthService).login('u', 'p').subscribe();
    const res: AuthResponse = {
      accessToken: 't', tokenType: 'Bearer', expiresIn: 900,
      user: { id: 1, username: 'u', email: '', fullName: 'U', role: 'TSC_NHAP', status: 'ACTIVE', createdAt: '', permissions },
    };
    backend.expectOne('/api/v1/auth/login').flush(res);
    const fixture = TestBed.createComponent(CostPricesPage);
    fixture.detectChanges();
    await fixture.whenStable();
    backend.expectOne((r) => r.url === '/api/v1/cost-prices').flush({ items: rows, page: 0, size: 20, totalItems: 2, totalPages: 1 });
    await fixture.whenStable();
    return fixture;
  }

  afterEach(() => backend.verify());

  it('shows Vietnamese-formatted prices and dates without float conversion', async () => {
    const fixture = await setup(['COST_PRICE_VIEW', 'COST_PRICE_MANAGE']);
    const text = (fixture.nativeElement as HTMLElement).querySelector('tbody')!.textContent!;
    expect(text).toContain('25/11/2026');
    expect(text).toContain('25.350,5');
    expect(text).toContain('165,25');
    expect(text).toContain('@tsc2');
  });

  it('view-only users see the table but no add / update / delete controls', async () => {
    const fixture = await setup(['COST_PRICE_VIEW']);
    const el = fixture.nativeElement as HTMLElement;
    expect(el.querySelectorAll('tbody tr').length).toBe(2);
    expect(el.querySelector('[title="Cập nhật"]')).toBeNull();
    expect(el.querySelector('tbody input[type=checkbox]')).toBeNull();
    expect(Array.from(el.querySelectorAll('.card button')).some((b) => b.textContent?.includes('Thêm giá vốn'))).toBe(false);
  });

  it('bulk-deletes the selected rows', async () => {
    const fixture = await setup(['COST_PRICE_VIEW', 'COST_PRICE_MANAGE']);
    const el = fixture.nativeElement as HTMLElement;
    const selectAll = el.querySelector<HTMLInputElement>('thead input[type=checkbox]')!;
    selectAll.checked = true;
    selectAll.dispatchEvent(new Event('change'));
    await fixture.whenStable();
    const bulk = Array.from(el.querySelectorAll('button')).find((b) => b.textContent?.includes('Xóa đã chọn (2)'))!;
    bulk.click();
    await fixture.whenStable();
    const confirm = Array.from(el.querySelectorAll('dialog button.btn-danger'))[0] as HTMLButtonElement;
    confirm.click();
    const req = backend.expectOne('/api/v1/cost-prices/bulk-delete');
    expect(req.request.body).toEqual({ ids: [1, 2] });
    req.flush({ deleted: 2 });
    await fixture.whenStable();
    backend.expectOne((r) => r.url === '/api/v1/cost-prices').flush({ items: [], page: 0, size: 20, totalItems: 0, totalPages: 0 });
  });
});

describe('priceRules', () => {
  const group = (buy: string, sell: string) =>
    new FormGroup({ bankBuyPrice: new FormControl(buy), bankSellPrice: new FormControl(sell) });

  it('requires sell >= buy using exact decimal comparison', () => {
    expect(priceRules(group('25350.5', '25700'))).toBeNull();
    expect(priceRules(group('25350.5', '25350.50'))).toBeNull();
    expect(priceRules(group('25700', '25350.999999'))).toEqual({ sellBelowBuy: true });
    expect(priceRules(group('0', '1'))).toEqual({ zeroPrice: true });
  });
});
