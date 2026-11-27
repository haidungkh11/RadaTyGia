/**
 * Roles (ADR-0008), mirrors backend `Role`: TSC_NHAP / TSC_DUYET = Trụ sở chính (both hold every permission),
 * RM = cán bộ KDNT chi nhánh, LD_CN = lãnh đạo chi nhánh (view only), KH = khách hàng doanh nghiệp.
 */
export type Role = 'TSC_NHAP' | 'TSC_DUYET' | 'RM' | 'LD_CN' | 'KH';

export const ALL_ROLES: readonly Role[] = ['TSC_NHAP', 'TSC_DUYET', 'RM', 'LD_CN', 'KH'];

export const ROLE_LABELS: Readonly<Record<Role, string>> = {
  TSC_NHAP: 'TSC nhập',
  TSC_DUYET: 'TSC duyệt',
  RM: 'Cán bộ KDNT chi nhánh',
  LD_CN: 'Lãnh đạo chi nhánh',
  KH: 'Khách hàng',
};

export const HEAD_OFFICE_ROLES: readonly Role[] = ['TSC_NHAP', 'TSC_DUYET'];
/** Roles that must be assigned to a branch. */
export const BRANCH_ROLES: readonly Role[] = ['RM', 'LD_CN'];

export function isHeadOfficeRole(role: Role): boolean {
  return HEAD_OFFICE_ROLES.includes(role);
}

export function requiresBranch(role: Role): boolean {
  return BRANCH_ROLES.includes(role);
}

/** Permission codes; mirrors backend `Permission`. Head-office roles always hold all of them. */
export type Permission =
  | 'DASHBOARD_VIEW'
  | 'COST_PRICE_VIEW'
  | 'COST_PRICE_MANAGE'
  | 'GAP_CURVE_VIEW'
  | 'GAP_CURVE_MANAGE'
  | 'USER_VIEW'
  | 'USER_CREATE'
  | 'USER_UPDATE'
  | 'USER_ROLE_ASSIGN'
  | 'USER_LOCK'
  | 'USER_PASSWORD_RESET'
  | 'BRANCH_MANAGE'
  | 'REFERENCE_DATA_MANAGE'
  | 'CUSTOMER_VIEW'
  | 'CUSTOMER_MANAGE'
  | 'DATA_IMPORT'
  | 'AUDIT_VIEW'
  | 'ROLE_PERMISSION_MANAGE';

export type UserStatus = 'ACTIVE' | 'DISABLED';

/** A user as returned by the user-management API (mirrors backend `UserResponse`). */
export interface UserSummary {
  id: number;
  username: string;
  email: string;
  fullName: string;
  role: Role;
  status: UserStatus;
  createdAt: string;
  /** Branch of RM / LD_CN users; null otherwise. */
  branchId?: number | null;
  branchCode?: string | null;
  branchName?: string | null;
}

/** The signed-in user with effective permissions (mirrors backend `CurrentUserResponse`). */
export interface CurrentUser extends UserSummary {
  permissions: Permission[];
}

export interface AuthResponse {
  accessToken: string;
  tokenType: 'Bearer';
  expiresIn: number;
  user: CurrentUser;
}

export interface RegisterRequest {
  username: string;
  email: string;
  password: string;
  fullName: string;
}
