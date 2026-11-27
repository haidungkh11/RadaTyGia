package vn.radartygia.permission.dto;

import java.util.List;
import vn.radartygia.permission.entity.Permission;
import vn.radartygia.user.entity.Role;

/** Permission catalog plus the current grants of every role. */
public record PermissionMatrixResponse(List<PermissionInfo> permissions, List<RoleGrants> roles) {

    public record PermissionInfo(String code, String group, String label, boolean grantable) {
        public static PermissionInfo from(Permission p) {
            return new PermissionInfo(p.name(), p.group(), p.label(), p.grantable());
        }
    }

    /** {@code editable = false} for head-office roles (TSC_NHAP / TSC_DUYET), which always hold every permission. */
    public record RoleGrants(Role role, String label, boolean editable, List<String> permissions) {
    }
}
