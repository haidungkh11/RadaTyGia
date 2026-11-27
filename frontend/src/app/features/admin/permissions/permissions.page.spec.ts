import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { PermissionMatrix } from '../admin-api.service';
import { PermissionsPage } from './permissions.page';

const matrix: PermissionMatrix = {
  permissions: [
    { code: 'DASHBOARD_VIEW', group: 'Chung', label: 'Xem dashboard', grantable: true },
    { code: 'USER_VIEW', group: 'Người dùng', label: 'Xem danh sách người dùng', grantable: true },
    { code: 'ROLE_PERMISSION_MANAGE', group: 'Hệ thống', label: 'Cấu hình phân quyền', grantable: false },
  ],
  roles: [
    { role: 'TSC_NHAP', label: 'TSC nhập', editable: false, permissions: ['DASHBOARD_VIEW', 'USER_VIEW', 'ROLE_PERMISSION_MANAGE'] },
    { role: 'RM', label: 'Cán bộ KDNT chi nhánh', editable: true, permissions: ['DASHBOARD_VIEW'] },
    { role: 'KH', label: 'Khách hàng', editable: true, permissions: ['DASHBOARD_VIEW'] },
  ],
};

describe('PermissionsPage', () => {
  it('locks the head-office columns and non-grantable rows, and saves a role with PUT', async () => {
    await TestBed.configureTestingModule({
      imports: [PermissionsPage],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();
    const backend = TestBed.inject(HttpTestingController);
    const fixture = TestBed.createComponent(PermissionsPage);
    backend.expectOne('/api/v1/permissions').flush(matrix);
    await fixture.whenStable();
    const el = fixture.nativeElement as HTMLElement;

    const toggle = (label: string) => el.querySelector<HTMLInputElement>(`input[aria-label="${label}"]`)!;
    expect(toggle('TSC_NHAP: Xem dashboard').disabled).toBe(true);
    expect(toggle('TSC_NHAP: Xem dashboard').checked).toBe(true);
    expect(toggle('RM: Cấu hình phân quyền').disabled).toBe(true);

    const cnUserView = toggle('RM: Xem danh sách người dùng');
    expect(cnUserView.checked).toBe(false);
    cnUserView.checked = true;
    cnUserView.dispatchEvent(new Event('change'));
    await fixture.whenStable();

    const save = Array.from(el.querySelectorAll('button')).find((b) => b.textContent?.includes('Lưu RM'))!;
    expect(save.disabled).toBe(false);
    save.click();
    const req = backend.expectOne('/api/v1/permissions/roles/RM');
    expect(req.request.method).toBe('PUT');
    expect([...(req.request.body as { permissions: string[] }).permissions].sort()).toEqual(['DASHBOARD_VIEW', 'USER_VIEW']);
    req.flush({ role: 'RM', label: 'Cán bộ KDNT chi nhánh', editable: true, permissions: ['DASHBOARD_VIEW', 'USER_VIEW'] });
    backend.verify();
  });
});
