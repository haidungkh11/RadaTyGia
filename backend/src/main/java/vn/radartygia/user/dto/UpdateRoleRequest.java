package vn.radartygia.user.dto;

import jakarta.validation.constraints.NotNull;
import vn.radartygia.user.entity.Role;

/**
 * Role assignment (phân giao). {@code branchId} is required for RM / LD_CN and ignored (cleared) for other roles.
 */
public record UpdateRoleRequest(@NotNull Role role, Long branchId) {
}
