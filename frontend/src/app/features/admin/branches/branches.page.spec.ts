import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';

import { AuthResponse, Permission } from '../../../core/auth/auth.models';
import { AuthService } from '../../../core/auth/auth.service';
import { Branch } from '../admin-api.service';
import { BranchesPage } from './branches.page';

const branches: Branch[] = [
  { id: 1, code: 'CN001', name: 'CN Hoàn Kiếm', region: 'BAC', status: 'ACTIVE', modifiedTime: '2026-11-26T00:00:00Z', modifiedBy: 'admin', version: 0 },
  { id: 2, code: 'CN002', name: 'CN Cũ', region: null, status: 'INACTIVE', modifiedTime: '2026-11-26T00:00:00Z', modifiedBy: 'admin', version: 3 },
];

describe('BranchesPage', () => {
  let backend: HttpTestingController;

  async function setup(permissions: Permission[]) {
    await TestBed.configureTestingModule({
      imports: [BranchesPage],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();
    backend = TestBed.inject(HttpTestingController);
    TestBed.inject(AuthService).login('u', 'p').subscribe();
    const res: AuthResponse = {
      accessToken: 't',
      tokenType: 'Bearer',
      expiresIn: 900,
      user: { id: 1, username: 'me', email: '', fullName: 'Me', role: 'TSC_NHAP', status: 'ACTIVE', createdAt: '', permissions },
    };
    backend.expectOne('/api/v1/auth/login').flush(res);
    const fixture = TestBed.createComponent(BranchesPage);
    backend.expectOne('/api/v1/branches').flush(branches);
    await fixture.whenStable();
    return fixture;
  }

  afterEach(() => backend.verify());

  it('lists branches with region and status', async () => {
    const el = (await setup(['BRANCH_MANAGE'])).nativeElement as HTMLElement;
    const rows = el.querySelectorAll('tbody tr');
    expect(rows.length).toBe(2);
    expect(rows[0].textContent).toContain('Miền Bắc');
    expect(rows[1].textContent).toContain('Ngừng');
    expect(Array.from(el.querySelectorAll('button')).some((b) => b.textContent?.includes('Nạp Excel'))).toBe(true);
  });

  it('hides management actions without BRANCH_MANAGE', async () => {
    const el = (await setup(['USER_VIEW'])).nativeElement as HTMLElement;
    expect(Array.from(el.querySelectorAll('button')).some((b) => b.textContent?.includes('Thêm chi nhánh'))).toBe(false);
    expect(el.querySelector('[title="Cập nhật"]')).toBeNull();
    expect(Array.from(el.querySelectorAll('button')).some((b) => b.textContent?.includes('Nạp Excel'))).toBe(false);
  });

  it('updates a branch with its current version', async () => {
    const fixture = await setup(['BRANCH_MANAGE']);
    const el = fixture.nativeElement as HTMLElement;
    el.querySelectorAll<HTMLButtonElement>('[title="Cập nhật"]')[1].click();
    await fixture.whenStable();
    const name = el.querySelector<HTMLInputElement>('#br-name')!;
    name.value = 'CN Mới';
    name.dispatchEvent(new Event('input'));
    el.querySelector<HTMLFormElement>('#branch-form')!.dispatchEvent(new Event('submit'));
    const req = backend.expectOne('/api/v1/branches/2');
    expect(req.request.method).toBe('PUT');
    expect(req.request.body).toEqual({ code: 'CN002', name: 'CN Mới', region: null, status: 'INACTIVE', version: 3 });
    req.flush({ ...branches[1], name: 'CN Mới', version: 4 });
    backend.expectOne('/api/v1/branches').flush(branches);
    await fixture.whenStable();
  });
});
