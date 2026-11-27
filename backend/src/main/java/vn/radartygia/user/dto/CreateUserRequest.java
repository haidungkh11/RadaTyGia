package vn.radartygia.user.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import vn.radartygia.user.entity.Role;

/**
 * Administrative account creation (requires USER_CREATE; head-office roles may only be assigned by head office).
 * {@code branchId} is required for RM / LD_CN and ignored for other roles.
 */
public record CreateUserRequest(
        @NotBlank @Pattern(regexp = "^[A-Za-z0-9._-]{3,50}$",
                message = "3-50 ký tự: chữ, số, dấu chấm, gạch dưới hoặc gạch ngang") String username,
        @NotBlank @Email @Size(max = 254) String email,
        @NotBlank @Size(min = 8, max = 72, message = "Mật khẩu phải từ 8 đến 72 ký tự") String password,
        @NotBlank @Size(max = 100) String fullName,
        @NotNull Role role,
        Long branchId) {

    @Override
    public String toString() {
        return "CreateUserRequest[username=" + username + ", role=" + role + ", branchId=" + branchId + ", password=***]";
    }
}
