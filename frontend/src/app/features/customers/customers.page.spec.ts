import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';

import { AuthResponse, Permission, Role } from '../../core/auth/auth.models';
import { AuthService } from '../../core/auth/auth.service';
import { Customer } from './customer-api.service';
import { CustomersPage } from './customers.page';

const customer = {
  id: 5,
  cif: 'KH-0215',
  name: 'CTCP Hóa chất Hòa Bình (giả lập)',
  segment: 'SME',
  branchId: 1,
  branchCode: 'CN001',
  branchName: 'CN Hoàn Kiếm',
  primaryRmId: 2,
  primaryRmUsername: 'rm01',
  primaryRmName: 'Nguyễn Văn A',
  mainRevenueCurrency: 'VND',
  usdLoanEligible: true,
  derivativeLimitUsd: '5000000.00',
  fxLoanLimitUsd: null,
  modifiedTime: '',
  modifiedBy: 'admin',
  version: 0,
} as unknown as Customer;

describe('CustomersPage', () => {
  let backend: HttpTestingController;

  async function setup(role: Role, permissions: Permission[]) {
    await TestBed.configureTestingModule({
      imports: [CustomersPage],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();
    backend = TestBed.inject(HttpTestingController);
    TestBed.inject(AuthService).login('u', 'p').subscribe();
    const res: AuthResponse = {
      accessToken: 't',
      tokenType: 'Bearer',
      expiresIn: 900,
      user: {
        id: 9, username: 'me', email: '', fullName: 'Me', role, status: 'ACTIVE', createdAt: '', permissions,
        branchId: role === 'RM' ? 1 : null, branchCode: role === 'RM' ? 'CN001' : null, branchName: role === 'RM' ? 'CN Hoàn Kiếm' : null,
      },
    };
    backend.expectOne('/api/v1/auth/login').flush(res);
    const fixture = TestBed.createComponent(CustomersPage);
    fixture.detectChanges();
    await fixture.whenStable();
    return fixture;
  }

  afterEach(() => backend.verify());

  it('shows the branch list of an RM without management actions', async () => {
    const fixture = await setup('RM', ['CUSTOMER_VIEW']);
    const req = backend.expectOne((r) => r.url === '/api/v1/customers');
    expect(req.request.params.get('branchId')).toBeNull();
    req.flush({ items: [customer], page: 0, size: 20, totalItems: 1, totalPages: 1 });
    await fixture.whenStable();
    const el = fixture.nativeElement as HTMLElement;
    expect(el.textContent).toContain('CN Hoàn Kiếm');
    expect(el.querySelector('tbody tr')?.textContent).toContain('5.000.000');
    expect(el.querySelector('tbody tr')?.textContent).toContain('Nguyễn Văn A');
    expect(Array.from(el.querySelectorAll('button')).some((b) => b.textContent?.includes('Thêm khách hàng'))).toBe(false);
    expect(el.querySelector('select[aria-label="Lọc theo chi nhánh"]')).toBeNull();
    expect(Array.from(el.querySelectorAll('button')).some((b) => b.textContent?.includes('Nạp Excel'))).toBe(false);
  });

  it('lets head office filter by branch and add customers', async () => {
    const fixture = await setup('TSC_NHAP', ['CUSTOMER_VIEW', 'CUSTOMER_MANAGE', 'USER_VIEW', 'BRANCH_MANAGE']);
    backend.expectOne('/api/v1/branches').flush([
      { id: 1, code: 'CN001', name: 'CN Hoàn Kiếm', region: 'BAC', status: 'ACTIVE', modifiedTime: '', modifiedBy: '', version: 0 },
    ]);
    backend.expectOne((r) => r.url === '/api/v1/customers').flush({ items: [], page: 0, size: 20, totalItems: 0, totalPages: 0 });
    await fixture.whenStable();
    const el = fixture.nativeElement as HTMLElement;
    expect(el.textContent).toContain('Chưa có khách hàng nào');
    expect(Array.from(el.querySelectorAll('button')).some((b) => b.textContent?.includes('Thêm khách hàng'))).toBe(true);
    expect(Array.from(el.querySelectorAll('button')).some((b) => b.textContent?.includes('Nạp Excel'))).toBe(true);

    const select = el.querySelector<HTMLSelectElement>('select[aria-label="Lọc theo chi nhánh"]')!;
    select.value = '1';
    select.dispatchEvent(new Event('change'));
    await fixture.whenStable();
    const req = backend.expectOne((r) => r.url === '/api/v1/customers');
    expect(req.request.params.get('branchId')).toBe('1');
    req.flush({ items: [], page: 0, size: 20, totalItems: 0, totalPages: 0 });
  });
});
