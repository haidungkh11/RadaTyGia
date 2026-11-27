import { CurrentUser, Permission } from '../auth/auth.models';

export interface NavItem {
  title: string;
  url: string;
  icon: string;
  /** Permission required to see the item (UX only; the backend enforces access). Undefined = every signed-in user. */
  permission?: Permission;
}

export interface NavGroup {
  title: string;
  items: NavItem[];
}

export const NAVIGATION: NavGroup[] = [
  {
    title: 'Tổng quan',
    items: [{ title: 'Dashboard', url: '/dashboard', icon: 'ti ti-dashboard' }],
  },
  {
    title: 'Tỷ giá',
    items: [
      { title: 'Bảng giá vốn', url: '/cost-prices', icon: 'ti ti-report-money', permission: 'COST_PRICE_VIEW' },
      { title: 'Đường cong gap lãi suất', url: '/gap-curve', icon: 'ti ti-chart-line', permission: 'GAP_CURVE_VIEW' },
    ],
  },
  {
    title: 'Khách hàng',
    items: [
      { title: 'Khách hàng', url: '/customers', icon: 'ti ti-building-store', permission: 'CUSTOMER_VIEW' },
      { title: 'Nạp dữ liệu', url: '/data-import', icon: 'ti ti-database-import', permission: 'DATA_IMPORT' },
    ],
  },
  {
    title: 'Quản trị',
    items: [
      { title: 'Người dùng', url: '/admin/users', icon: 'ti ti-users', permission: 'USER_VIEW' },
      { title: 'Chi nhánh', url: '/admin/branches', icon: 'ti ti-building-bank', permission: 'BRANCH_MANAGE' },
      { title: 'Ngày nghỉ', url: '/admin/holidays', icon: 'ti ti-calendar-off', permission: 'REFERENCE_DATA_MANAGE' },
      { title: 'Phân quyền', url: '/admin/permissions', icon: 'ti ti-shield-lock', permission: 'ROLE_PERMISSION_MANAGE' },
      { title: 'Nhật ký thao tác', url: '/admin/audit', icon: 'ti ti-history', permission: 'AUDIT_VIEW' },
    ],
  },
  {
    title: 'Tài khoản',
    items: [{ title: 'Hồ sơ cá nhân', url: '/profile', icon: 'ti ti-user-circle' }],
  },
];

/** Filters items by the user's permissions and drops empty groups. */
export function navigationFor(user: CurrentUser | null): NavGroup[] {
  if (user === null) {
    return [];
  }
  const allowed = (p?: Permission) => !p || user.permissions.includes(p);
  return NAVIGATION.map((g) => ({ ...g, items: g.items.filter((i) => allowed(i.permission)) })).filter(
    (g) => g.items.length > 0,
  );
}
