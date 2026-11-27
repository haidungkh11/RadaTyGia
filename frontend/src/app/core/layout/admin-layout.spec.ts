import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';

import { AuthResponse, Permission, Role } from '../auth/auth.models';
import { AuthService } from '../auth/auth.service';
import { AdminLayout, greetingFor, initialsOf } from './admin-layout';
import { navigationFor } from './navigation';

const ALL: Permission[] = ['DASHBOARD_VIEW', 'COST_PRICE_VIEW', 'COST_PRICE_MANAGE', 'USER_VIEW', 'USER_CREATE', 'USER_UPDATE',
  'USER_ROLE_ASSIGN', 'USER_LOCK', 'USER_PASSWORD_RESET', 'AUDIT_VIEW', 'ROLE_PERMISSION_MANAGE'];
const KH_DEFAULT: Permission[] = ['DASHBOARD_VIEW'];
const CN_DEFAULT: Permission[] = ['DASHBOARD_VIEW', 'COST_PRICE_VIEW'];

function loginAs(role: Role, permissions: Permission[] = role === 'TSC_NHAP' ? ALL : KH_DEFAULT): void {
  TestBed.inject(AuthService).login('u', 'p').subscribe();
  const res: AuthResponse = {
    accessToken: 't',
    tokenType: 'Bearer',
    expiresIn: 900,
    user: { id: 1, username: 'u', email: 'u@x.test', fullName: 'Nguyễn Văn An', role, status: 'ACTIVE', createdAt: '', permissions },
  };
  TestBed.inject(HttpTestingController).expectOne('/api/v1/auth/login').flush(res);
}

describe('AdminLayout', () => {
  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [AdminLayout],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();
  });

  const menuLabels = (el: HTMLElement) =>
    Array.from(el.querySelectorAll('.pc-sidebar .coded-mtext')).map((e) => e.textContent?.trim());

  it('hides the admin menu from KH', async () => {
    loginAs('KH');
    const fixture = TestBed.createComponent(AdminLayout);
    await fixture.whenStable();
    const el = fixture.nativeElement as HTMLElement;
    expect(menuLabels(el)).toEqual(['Dashboard', 'Hồ sơ cá nhân']);
    expect(el.querySelector('.user-initials')?.textContent?.trim()).toBe('NA');
  });

  it('shows the admin menu to TSC', async () => {
    loginAs('TSC_NHAP');
    const fixture = TestBed.createComponent(AdminLayout);
    await fixture.whenStable();
    expect(menuLabels(fixture.nativeElement as HTMLElement)).toEqual(
      expect.arrayContaining(['Người dùng', 'Phân quyền', 'Nhật ký thao tác']),
    );
  });

  it('builds the menu from permissions, not roles', async () => {
    loginAs('RM', ['DASHBOARD_VIEW', 'USER_VIEW']);
    const fixture = TestBed.createComponent(AdminLayout);
    await fixture.whenStable();
    expect(menuLabels(fixture.nativeElement as HTMLElement)).toEqual(['Dashboard', 'Người dùng', 'Hồ sơ cá nhân']);
  });

  it('toggles the profile dropdown and keeps the disclaimer in the footer', async () => {
    loginAs('KH');
    const fixture = TestBed.createComponent(AdminLayout);
    await fixture.whenStable();
    const el = fixture.nativeElement as HTMLElement;
    const menu = el.querySelector('.dropdown-user-profile');
    expect(menu?.classList.contains('show')).toBe(false);
    (el.querySelector('.header-user-profile button') as HTMLButtonElement).click();
    await fixture.whenStable();
    expect(menu?.classList.contains('show')).toBe(true);
    expect(el.querySelector('footer')?.textContent).toContain('không phải giá giao dịch');
  });
});

describe('layout helpers', () => {
  it('navigationFor drops groups without visible items', () => {
    const user = (permissions: Permission[]) => ({
      id: 1, username: 'u', email: '', fullName: '', role: 'RM' as Role, status: 'ACTIVE' as const, createdAt: '', permissions,
    });
    expect(navigationFor(null)).toEqual([]);
    expect(navigationFor(user(KH_DEFAULT)).map((g) => g.title)).toEqual(['Tổng quan', 'Tài khoản']);
    expect(navigationFor(user(CN_DEFAULT)).map((g) => g.title)).toEqual(['Tổng quan', 'Tỷ giá', 'Tài khoản']);
    expect(navigationFor(user(ALL)).map((g) => g.title)).toContain('Quản trị');
  });

  it('initialsOf and greetingFor', () => {
    expect(initialsOf('Quản trị hệ thống')).toBe('QT');
    expect(initialsOf('  ')).toBe('?');
    expect(greetingFor(8)).toBe('Chào buổi sáng');
    expect(greetingFor(20)).toBe('Chào buổi tối');
  });
});
