import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';

import { AuthResponse, Permission, Role, UserSummary } from '../../../core/auth/auth.models';
import { AuthService } from '../../../core/auth/auth.service';
import { UsersPage } from './users.page';

const users: UserSummary[] = [
  { id: 1, username: 'admin', email: 'a@x.test', fullName: 'Quản trị', role: 'TSC_NHAP', status: 'ACTIVE', createdAt: '2026-11-25T00:00:00Z' },
  { id: 2, username: 'kh1', email: 'k@x.test', fullName: 'Khách Một', role: 'KH', status: 'DISABLED', createdAt: '2026-11-25T00:00:00Z' },
];

describe('UsersPage', () => {
  let backend: HttpTestingController;

  async function setup(role: Role, permissions: Permission[], id = 1) {
    await TestBed.configureTestingModule({
      imports: [UsersPage],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();
    backend = TestBed.inject(HttpTestingController);
    TestBed.inject(AuthService).login('u', 'p').subscribe();
    const res: AuthResponse = {
      accessToken: 't',
      tokenType: 'Bearer',
      expiresIn: 900,
      user: { id, username: 'me', email: 'me@x.test', fullName: 'Me', role, status: 'ACTIVE', createdAt: '', permissions },
    };
    backend.expectOne('/api/v1/auth/login').flush(res);
    const fixture = TestBed.createComponent(UsersPage);
    fixture.detectChanges();
    await fixture.whenStable();
    const req = backend.expectOne((r) => r.url === '/api/v1/users');
    expect(req.request.params.get('page')).toBe('0');
    req.flush({ items: users, page: 0, size: 10, totalItems: 2, totalPages: 1 });
    await fixture.whenStable();
    return fixture;
  }

  afterEach(() => backend.verify());

  it('lists users with role/status badges and all actions for TSC (except on self)', async () => {
    const fixture = await setup('TSC_NHAP', ['USER_VIEW', 'USER_CREATE', 'USER_UPDATE', 'USER_ROLE_ASSIGN', 'USER_LOCK', 'USER_PASSWORD_RESET']);
    const el = fixture.nativeElement as HTMLElement;
    const rows = el.querySelectorAll('tbody tr');
    expect(rows.length).toBe(2);
    expect(rows[1].textContent).toContain('Đã khóa');
    const addButton = () => Array.from(el.querySelectorAll('button')).find((b) => b.textContent?.includes('Thêm người dùng'));
    expect(addButton()).toBeDefined();
    // Own row: no role change / lock buttons.
    expect(rows[0].querySelector('[title="Khóa tài khoản"]')).toBeNull();
    expect(rows[1].querySelector('[title="Mở khóa"]')).not.toBeNull();
  });

  it('hides actions the operator lacks and protects head-office rows from branch users', async () => {
    const fixture = await setup('RM', ['USER_VIEW', 'USER_LOCK'], 99);
    const el = fixture.nativeElement as HTMLElement;
    const rows = el.querySelectorAll('tbody tr');
    expect(Array.from(el.querySelectorAll('.card button')).some((b) => b.textContent?.includes('Thêm người dùng'))).toBe(false);
    expect(rows[0].textContent).toContain('Chỉ Trụ sở chính');
    expect(rows[1].querySelector('[title="Sửa thông tin"]')).toBeNull();
    expect(rows[1].querySelector('[title="Mở khóa"]')).not.toBeNull();
  });

  it('filters by role on the server', async () => {
    const fixture = await setup('TSC_NHAP', ['USER_VIEW']);
    const select = (fixture.nativeElement as HTMLElement).querySelector<HTMLSelectElement>('select[aria-label="Lọc theo vai trò"]')!;
    select.value = 'RM';
    select.dispatchEvent(new Event('change'));
    fixture.detectChanges();
    await fixture.whenStable();
    const req = backend.expectOne((r) => r.url === '/api/v1/users');
    expect(req.request.params.get('role')).toBe('RM');
    req.flush({ items: [], page: 0, size: 10, totalItems: 0, totalPages: 0 });
    await fixture.whenStable();
    expect((fixture.nativeElement as HTMLElement).textContent).toContain('Không tìm thấy người dùng phù hợp');
  });
});
