import { ChangeDetectionStrategy, Component, computed, input } from '@angular/core';

import { ROLE_LABELS, Role, UserStatus } from '../../core/auth/auth.models';

@Component({
  selector: 'app-role-badge',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `<span class="badge" [class]="'role-badge-' + role()" [title]="label()">{{ role() }} · {{ label() }}</span>`,
})
export class RoleBadge {
  readonly role = input.required<Role>();
  protected readonly label = computed(() => ROLE_LABELS[this.role()]);
}

@Component({
  selector: 'app-status-badge',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (status() === 'ACTIVE') {
      <span class="badge bg-light-success"><i class="ti ti-circle-check me-1" aria-hidden="true"></i>Hoạt động</span>
    } @else {
      <span class="badge bg-light-danger"><i class="ti ti-lock me-1" aria-hidden="true"></i>Đã khóa</span>
    }
  `,
})
export class StatusBadge {
  readonly status = input.required<UserStatus>();
}
