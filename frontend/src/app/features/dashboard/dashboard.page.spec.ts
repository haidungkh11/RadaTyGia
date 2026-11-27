import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';

import { AuthResponse, Permission, Role } from '../../core/auth/auth.models';
import { AuthService } from '../../core/auth/auth.service';
import { localTodayIso } from './daily-charts.model';
import { DashboardPage } from './dashboard.page';

describe('DashboardPage', () => {
  let backend: HttpTestingController;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [DashboardPage],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();
    backend = TestBed.inject(HttpTestingController);
  });

  afterEach(() => backend.verify());

  function loginAs(role: Role, permissions: Permission[]): void {
    TestBed.inject(AuthService).login('u', 'p').subscribe();
    const res: AuthResponse = {
      accessToken: 't',
      tokenType: 'Bearer',
      expiresIn: 900,
      user: { id: 1, username: 'u', email: 'u@x.test', fullName: 'User A', role, status: 'ACTIVE', createdAt: '2026-11-25T00:00:00Z', permissions },
    };
    backend.expectOne('/api/v1/auth/login').flush(res);
  }

  it('shows the project name from /info and does not call the admin API without USER_VIEW', async () => {
    loginAs('KH', ['DASHBOARD_VIEW']);
    const fixture = TestBed.createComponent(DashboardPage);
    fixture.detectChanges();
    backend.expectOne('/api/v1/info').flush({ name: 'Radar Tỷ Giá' });
    backend.expectNone((r) => r.url.startsWith('/api/v1/users'));
    await fixture.whenStable();
    const text = (fixture.nativeElement as HTMLElement).textContent ?? '';
    expect(text).toContain('Radar Tỷ Giá');
    expect(text).toContain('Chưa có dữ liệu tỷ giá');
    expect(text).not.toContain('Biến động theo ngày');
    backend.expectNone((r) => r.url.startsWith('/api/v1/cost-prices') || r.url.startsWith('/api/v1/gap-curves'));
  });

  it('shows the user count with USER_VIEW', async () => {
    loginAs('RM', ['DASHBOARD_VIEW', 'USER_VIEW']);
    const fixture = TestBed.createComponent(DashboardPage);
    fixture.detectChanges();
    backend.expectOne('/api/v1/info').flush({ name: 'Radar Tỷ Giá' });
    backend.expectOne((r) => r.url === '/api/v1/users').flush({ items: [], page: 0, size: 1, totalItems: 3, totalPages: 3 });
    await fixture.whenStable();
    expect((fixture.nativeElement as HTMLElement).textContent).toContain('Tổng số tài khoản');
  });

  function page<T>(items: T[]) {
    return { items, page: 0, size: 100, totalItems: items.length, totalPages: 1 };
  }

  it('draws daily cost-price and gap charts from real data (USD and 1M by default, 30 days ending today)', async () => {
    loginAs('RM', ['DASHBOARD_VIEW', 'COST_PRICE_VIEW', 'GAP_CURVE_VIEW']);
    const today = localTodayIso(new Date());
    const fixture = TestBed.createComponent(DashboardPage);
    fixture.detectChanges();
    backend.expectOne('/api/v1/info').flush({ name: 'Radar Tỷ Giá' });
    backend.expectOne('/api/v1/cost-prices/currencies').flush(['EUR', 'USD']);
    await fixture.whenStable();

    const series = backend.expectOne((r) => r.url === '/api/v1/gap-curves/series');
    expect(series.request.params.get('tenor')).toBe('1M');
    expect(series.request.params.get('to')).toBe(today);
    series.flush({
      tenor: '1M',
      days: 30,
      from: series.request.params.get('from'),
      to: today,
      points: [
        {
          dataDate: today, versionId: 3, spotBuy: '25745.000000', spotSell: '25755.000000', gapBuy: '2.2500',
          gapSell: '2.7000', pointBuy: '48', pointSell: '57', deltaBuy: null, deltaSell: null,
        },
      ],
    });

    const costs = backend.match((r) => r.url === '/api/v1/cost-prices');
    expect(costs).toHaveLength(2);
    const inRange = costs.find((r) => r.request.params.has('from'));
    const before = costs.find((r) => !r.request.params.has('from'));
    expect(inRange?.request.params.get('baseCurrency')).toBe('USD');
    expect(inRange?.request.params.get('to')).toBe(today);
    expect(before?.request.params.get('size')).toBe('1');
    inRange?.flush(page([{ id: 1, baseCurrency: 'USD', quoteCurrency: 'VND', dataDate: today, bankBuyPrice: '25745.000000',
      bankSellPrice: '25755.000000', createdTime: '', createdBy: '', modifiedTime: '', modifiedBy: '', version: 0 }]));
    before?.flush(page([]));
    await fixture.whenStable();

    const text = (fixture.nativeElement as HTMLElement).textContent ?? '';
    expect(text).toContain('Biến động theo ngày');
    expect(text).toContain('NH mua 25.745');
    expect(text).toContain('gap mua 2,25');
    expect((fixture.nativeElement as HTMLElement).querySelectorAll('app-line-chart canvas')).toHaveLength(2);
  });

  it('shows explicit empty states instead of charts when there is no data', async () => {
    loginAs('RM', ['DASHBOARD_VIEW', 'COST_PRICE_VIEW', 'GAP_CURVE_VIEW']);
    const fixture = TestBed.createComponent(DashboardPage);
    fixture.detectChanges();
    backend.expectOne('/api/v1/info').flush({ name: 'Radar Tỷ Giá' });
    backend.expectOne('/api/v1/cost-prices/currencies').flush([]);
    await fixture.whenStable();
    const series = backend.expectOne((r) => r.url === '/api/v1/gap-curves/series');
    series.flush({ tenor: '1M', days: 30, from: '', to: '', points: [] });
    backend.expectNone((r) => r.url === '/api/v1/cost-prices');
    await fixture.whenStable();

    const el = fixture.nativeElement as HTMLElement;
    expect(el.textContent).toContain('Chưa có giá vốn nào được nhập.');
    expect(el.textContent).toContain('Chưa có phiên đường cong gap trong 30 ngày gần nhất.');
    expect(el.querySelectorAll('app-line-chart')).toHaveLength(0);
  });
});
