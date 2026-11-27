import { HttpClient, HttpParams } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';

import { API_BASE_URL } from '../../core/api-config';
import { Permission, Role, UserStatus, UserSummary } from '../../core/auth/auth.models';

export interface Page<T> {
  items: T[];
  page: number;
  size: number;
  totalItems: number;
  totalPages: number;
}

export interface UserQuery {
  q?: string;
  role?: Role | '';
  status?: UserStatus | '';
  page: number;
  size: number;
  sort?: string;
}

export interface CreateUserRequest {
  username: string;
  email: string;
  password: string;
  fullName: string;
  role: Role;
  /** Required for RM / LD_CN. */
  branchId?: number | null;
}

export type BranchStatus = 'ACTIVE' | 'INACTIVE';
export type Region = 'BAC' | 'TRUNG' | 'NAM';

export const REGION_LABELS: Readonly<Record<Region, string>> = { BAC: 'Miền Bắc', TRUNG: 'Miền Trung', NAM: 'Miền Nam' };

/** Chi nhánh (mirrors backend `BranchResponse`). */
export interface Branch {
  id: number;
  code: string;
  name: string;
  region: Region | null;
  status: BranchStatus;
  modifiedTime: string;
  modifiedBy: string;
  version: number;
}

export interface BranchRequest {
  code: string;
  name: string;
  region: Region | null;
  status: BranchStatus;
  version?: number;
}

export interface UpdateUserRequest {
  fullName: string;
  email: string;
}

export interface PermissionInfo {
  code: Permission;
  group: string;
  label: string;
  grantable: boolean;
}

export interface RoleGrants {
  role: Role;
  label: string;
  editable: boolean;
  permissions: Permission[];
}

export interface PermissionMatrix {
  permissions: PermissionInfo[];
  roles: RoleGrants[];
}

export interface AuditEvent {
  id: number;
  occurredAt: string;
  actorUsername: string;
  action: string;
  actionLabel: string;
  targetType: string | null;
  targetId: string | null;
  targetLabel: string | null;
  details: string | null;
  correlationId: string | null;
}

/** HTTP access for the administration screens. Authorization is enforced by the backend. */
@Injectable({ providedIn: 'root' })
export class AdminApiService {
  private readonly http = inject(HttpClient);
  private readonly base = inject(API_BASE_URL);

  searchUsers(query: UserQuery): Observable<Page<UserSummary>> {
    let params = new HttpParams().set('page', query.page).set('size', query.size);
    if (query.q?.trim()) {
      params = params.set('q', query.q.trim());
    }
    if (query.role) {
      params = params.set('role', query.role);
    }
    if (query.status) {
      params = params.set('status', query.status);
    }
    if (query.sort) {
      params = params.set('sort', query.sort);
    }
    return this.http.get<Page<UserSummary>>(`${this.base}/users`, { params });
  }

  createUser(body: CreateUserRequest): Observable<UserSummary> {
    return this.http.post<UserSummary>(`${this.base}/users`, body);
  }

  updateUser(id: number, body: UpdateUserRequest): Observable<UserSummary> {
    return this.http.patch<UserSummary>(`${this.base}/users/${id}`, body);
  }

  /** Role and branch assignment; the branch is required for RM / LD_CN and cleared for other roles. */
  changeRole(id: number, role: Role, branchId: number | null = null): Observable<UserSummary> {
    return this.http.patch<UserSummary>(`${this.base}/users/${id}/role`, { role, branchId });
  }

  branches(): Observable<Branch[]> {
    return this.http.get<Branch[]>(`${this.base}/branches`);
  }

  createBranch(body: BranchRequest): Observable<Branch> {
    return this.http.post<Branch>(`${this.base}/branches`, body);
  }

  updateBranch(id: number, body: BranchRequest): Observable<Branch> {
    return this.http.put<Branch>(`${this.base}/branches/${id}`, body);
  }

  lock(id: number): Observable<UserSummary> {
    return this.http.post<UserSummary>(`${this.base}/users/${id}/lock`, null);
  }

  unlock(id: number): Observable<UserSummary> {
    return this.http.post<UserSummary>(`${this.base}/users/${id}/unlock`, null);
  }

  resetPassword(id: number, newPassword: string): Observable<void> {
    return this.http.post<void>(`${this.base}/users/${id}/reset-password`, { newPassword });
  }

  permissionMatrix(): Observable<PermissionMatrix> {
    return this.http.get<PermissionMatrix>(`${this.base}/permissions`);
  }

  updateRolePermissions(role: Role, permissions: Permission[]): Observable<RoleGrants> {
    return this.http.put<RoleGrants>(`${this.base}/permissions/roles/${role}`, { permissions });
  }

  auditEvents(page: number, size: number, action?: string): Observable<Page<AuditEvent>> {
    let params = new HttpParams().set('page', page).set('size', size);
    if (action) {
      params = params.set('action', action);
    }
    return this.http.get<Page<AuditEvent>>(`${this.base}/audit-events`, { params });
  }
}
