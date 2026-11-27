import { Routes } from '@angular/router';

import { authGuard, guestGuard, permissionGuard } from './core/auth/auth.guards';
import { AdminLayout } from './core/layout/admin-layout';

// Route guards here are UX only. Authorization is always enforced by the backend.
export const routes: Routes = [
  { path: '', pathMatch: 'full', redirectTo: 'dashboard' },
  {
    path: 'login',
    title: 'Đăng nhập | Radar Tỷ Giá',
    canActivate: [guestGuard],
    loadComponent: () => import('./features/auth/login.page').then((m) => m.LoginPage),
  },
  {
    path: 'register',
    title: 'Đăng ký | Radar Tỷ Giá',
    canActivate: [guestGuard],
    loadComponent: () => import('./features/auth/register.page').then((m) => m.RegisterPage),
  },
  {
    path: '',
    component: AdminLayout,
    canActivate: [authGuard],
    children: [
      {
        path: 'dashboard',
        title: 'Dashboard | Radar Tỷ Giá',
        loadComponent: () =>
          import('./features/dashboard/dashboard.page').then((m) => m.DashboardPage),
      },
      {
        path: 'cost-prices',
        title: 'Bảng giá vốn | Radar Tỷ Giá',
        canActivate: [permissionGuard('COST_PRICE_VIEW')],
        loadComponent: () =>
          import('./features/cost-prices/cost-prices.page').then((m) => m.CostPricesPage),
      },
      {
        path: 'gap-curve',
        title: 'Đường cong gap lãi suất | Radar Tỷ Giá',
        canActivate: [permissionGuard('GAP_CURVE_VIEW')],
        loadComponent: () => import('./features/gap-curve/gap-curve.page').then((m) => m.GapCurvePage),
      },
      {
        path: 'gap-curve/history',
        title: 'Lịch sử gap LS | Radar Tỷ Giá',
        canActivate: [permissionGuard('GAP_CURVE_VIEW')],
        loadComponent: () =>
          import('./features/gap-curve/gap-history.page').then((m) => m.GapHistoryPage),
      },
      {
        path: 'gap-curve/history/:id',
        title: 'Phiên gap LS | Radar Tỷ Giá',
        canActivate: [permissionGuard('GAP_CURVE_VIEW')],
        loadComponent: () =>
          import('./features/gap-curve/gap-version.page').then((m) => m.GapVersionPage),
      },
      {
        path: 'customers',
        title: 'Khách hàng | Radar Tỷ Giá',
        canActivate: [permissionGuard('CUSTOMER_VIEW')],
        loadComponent: () => import('./features/customers/customers.page').then((m) => m.CustomersPage),
      },
      {
        path: 'customers/:id',
        title: 'Hồ sơ khách hàng | Radar Tỷ Giá',
        canActivate: [permissionGuard('CUSTOMER_VIEW')],
        loadComponent: () => import('./features/customers/customer-detail.page').then((m) => m.CustomerDetailPage),
      },
      {
        path: 'data-import',
        title: 'Nạp dữ liệu | Radar Tỷ Giá',
        canActivate: [permissionGuard('DATA_IMPORT')],
        loadComponent: () => import('./features/data-import/data-import.page').then((m) => m.DataImportPage),
      },
      { path: 'admin', pathMatch: 'full', redirectTo: 'admin/users' },
      {
        path: 'admin/holidays',
        title: 'Ngày nghỉ | Radar Tỷ Giá',
        canActivate: [permissionGuard('REFERENCE_DATA_MANAGE')],
        loadComponent: () => import('./features/data-import/holidays.page').then((m) => m.HolidaysPage),
      },
      {
        path: 'admin/users',
        title: 'Người dùng | Radar Tỷ Giá',
        canActivate: [permissionGuard('USER_VIEW')],
        loadComponent: () => import('./features/admin/users/users.page').then((m) => m.UsersPage),
      },
      {
        path: 'admin/branches',
        title: 'Chi nhánh | Radar Tỷ Giá',
        canActivate: [permissionGuard('BRANCH_MANAGE')],
        loadComponent: () => import('./features/admin/branches/branches.page').then((m) => m.BranchesPage),
      },
      {
        path: 'admin/permissions',
        title: 'Phân quyền | Radar Tỷ Giá',
        canActivate: [permissionGuard('ROLE_PERMISSION_MANAGE')],
        loadComponent: () =>
          import('./features/admin/permissions/permissions.page').then((m) => m.PermissionsPage),
      },
      {
        path: 'admin/audit',
        title: 'Nhật ký thao tác | Radar Tỷ Giá',
        canActivate: [permissionGuard('AUDIT_VIEW')],
        loadComponent: () => import('./features/admin/audit/audit.page').then((m) => m.AuditPage),
      },
      {
        path: 'profile',
        title: 'Hồ sơ cá nhân | Radar Tỷ Giá',
        loadComponent: () => import('./features/profile/profile.page').then((m) => m.ProfilePage),
      },
    ],
  },
  { path: '**', redirectTo: 'dashboard' },
];
