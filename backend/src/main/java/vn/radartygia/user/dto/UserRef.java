package vn.radartygia.user.dto;

import vn.radartygia.user.entity.Role;
import vn.radartygia.user.entity.User;

/**
 * Minimal view of a user for other modules (data scoping, "người phụ trách" references). {@code branchId} is null
 * for head office and customers.
 */
public record UserRef(Long id, String username, String fullName, Role role, Long branchId, boolean active) {

    public static UserRef from(User u) {
        return new UserRef(u.getId(), u.getUsername(), u.getFullName(), u.getRole(),
                u.getBranch() == null ? null : u.getBranch().getId(), u.isActive());
    }

    /** Head office sees every branch; RM / LD_CN only their own. */
    public boolean seesAllBranches() {
        return role.isHeadOffice();
    }
}
