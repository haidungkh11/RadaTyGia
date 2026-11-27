package vn.radartygia.user.dto;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import vn.radartygia.branch.entity.Branch;
import vn.radartygia.permission.entity.Permission;
import vn.radartygia.user.entity.Role;
import vn.radartygia.user.entity.User;
import vn.radartygia.user.entity.UserStatus;

/** The signed-in user plus effective permission codes (the UI uses them for menus; the API re-checks them). */
public record CurrentUserResponse(Long id, String username, String email, String fullName, Role role,
        UserStatus status, Instant createdAt, Long branchId, String branchCode, String branchName,
        List<String> permissions) {

    public static CurrentUserResponse from(User user, Set<Permission> permissions) {
        Branch b = user.getBranch();
        return new CurrentUserResponse(user.getId(), user.getUsername(), user.getEmail(), user.getFullName(),
                user.getRole(), user.getStatus(), user.getCreatedAt(),
                b == null ? null : b.getId(), b == null ? null : b.getCode(), b == null ? null : b.getName(),
                permissions.stream().map(Enum::name).sorted().toList());
    }
}
