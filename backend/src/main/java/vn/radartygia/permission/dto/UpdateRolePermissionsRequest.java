package vn.radartygia.permission.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.Set;
import vn.radartygia.permission.entity.Permission;

/** Full replacement of a role's permission set (unknown codes fail JSON binding with 400). */
public record UpdateRolePermissionsRequest(@NotNull @Size(max = 50) Set<Permission> permissions) {
}
