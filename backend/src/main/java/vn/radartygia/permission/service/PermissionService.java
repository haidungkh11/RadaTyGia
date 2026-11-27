package vn.radartygia.permission.service;

import java.util.Set;
import vn.radartygia.permission.dto.PermissionMatrixResponse;
import vn.radartygia.permission.entity.Permission;
import vn.radartygia.user.entity.Role;

public interface PermissionService {

    /** Effective permissions of a role; head-office roles always get every permission. */
    Set<Permission> permissionsOf(Role role);

    PermissionMatrixResponse matrix();

    /** Replaces the permissions of RM, LD_CN or KH. Head-office roles are not editable and non-grantable permissions are rejected. */
    PermissionMatrixResponse.RoleGrants updateRole(Role role, Set<Permission> permissions);
}
