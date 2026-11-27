import { HttpErrorResponse } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';

import { Permission, Role } from '../../../core/auth/auth.models';
import { toApiError } from '../../../core/http/api-error';
import { ToastService } from '../../../shared/ui/toast';
import { AdminApiService, PermissionInfo, PermissionMatrix, RoleGrants } from '../admin-api.service';

interface PermissionGroup {
  name: string;
  items: PermissionInfo[];
}

/** Editable role → permission matrix. Head-office columns (TSC_NHAP, TSC_DUYET) are fixed (always all permissions). */
@Component({
  selector: 'app-permissions-page',
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './permissions.page.html',
})
export class PermissionsPage {
  private readonly api = inject(AdminApiService);
  private readonly toast = inject(ToastService);

  protected readonly matrix = signal<PermissionMatrix | null>(null);
  protected readonly loadError = signal<string | null>(null);
  /** Working copy of the grants per editable role. */
  protected readonly draft = signal<Partial<Record<Role, Set<Permission>>>>({});
  protected readonly saving = signal<Role | null>(null);

  protected readonly groups = computed<PermissionGroup[]>(() => {
    const m = this.matrix();
    if (!m) {
      return [];
    }
    const byGroup = new Map<string, PermissionInfo[]>();
    for (const p of m.permissions) {
      byGroup.set(p.group, [...(byGroup.get(p.group) ?? []), p]);
    }
    return [...byGroup.entries()].map(([name, items]) => ({ name, items }));
  });

  protected readonly roles = computed<RoleGrants[]>(() => this.matrix()?.roles ?? []);

  constructor() {
    this.load();
  }

  protected load(): void {
    this.loadError.set(null);
    this.api.permissionMatrix().subscribe({
      next: (m) => {
        this.matrix.set(m);
        this.draft.set(Object.fromEntries(m.roles.filter((r) => r.editable).map((r) => [r.role, new Set(r.permissions)])));
      },
      error: (err: HttpErrorResponse) => this.loadError.set(toApiError(err).detail),
    });
  }

  protected isChecked(role: RoleGrants, permission: PermissionInfo): boolean {
    if (!role.editable) {
      return true;
    }
    return this.draft()[role.role]?.has(permission.code) ?? false;
  }

  protected isDisabled(role: RoleGrants, permission: PermissionInfo): boolean {
    return !role.editable || !permission.grantable || this.saving() !== null;
  }

  protected toggle(role: Role, permission: Permission, checked: boolean): void {
    this.draft.update((d) => {
      const next = new Set(d[role] ?? []);
      if (checked) {
        next.add(permission);
      } else {
        next.delete(permission);
      }
      return { ...d, [role]: next };
    });
  }

  protected isDirty(role: RoleGrants): boolean {
    const current = this.draft()[role.role];
    if (!role.editable || !current) {
      return false;
    }
    return current.size !== role.permissions.length || role.permissions.some((p) => !current.has(p));
  }

  protected reset(role: RoleGrants): void {
    this.draft.update((d) => ({ ...d, [role.role]: new Set(role.permissions) }));
  }

  protected save(role: RoleGrants): void {
    const permissions = [...(this.draft()[role.role] ?? [])];
    this.saving.set(role.role);
    this.api.updateRolePermissions(role.role, permissions).subscribe({
      next: (updated) => {
        this.matrix.update((m) =>
          m ? { ...m, roles: m.roles.map((r) => (r.role === updated.role ? updated : r)) } : m,
        );
        this.saving.set(null);
        this.toast.success(`Đã lưu phân quyền cho ${role.role} · ${role.label}.`);
      },
      error: (err: HttpErrorResponse) => {
        this.saving.set(null);
        this.toast.error(toApiError(err).detail);
      },
    });
  }
}
