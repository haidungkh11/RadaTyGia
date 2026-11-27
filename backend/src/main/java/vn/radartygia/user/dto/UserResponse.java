package vn.radartygia.user.dto;

import java.time.Instant;
import vn.radartygia.branch.entity.Branch;
import vn.radartygia.user.entity.Role;
import vn.radartygia.user.entity.User;
import vn.radartygia.user.entity.UserStatus;

/** Public view of a user. Never contains the password hash. Branch fields are null when no branch is assigned. */
public record UserResponse(
        Long id, String username, String email, String fullName, Role role, UserStatus status, Instant createdAt,
        Long branchId, String branchCode, String branchName) {

    public static UserResponse from(User user) {
        Branch b = user.getBranch();
        return new UserResponse(user.getId(), user.getUsername(), user.getEmail(), user.getFullName(),
                user.getRole(), user.getStatus(), user.getCreatedAt(),
                b == null ? null : b.getId(), b == null ? null : b.getCode(), b == null ? null : b.getName());
    }
}
