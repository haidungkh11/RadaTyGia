package vn.radartygia.user.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Self-registration request. There is deliberately no role field: self-registered users are always KH.
 * Password max length 72 matches the BCrypt input limit.
 */
public record RegisterRequest(
        @NotBlank @Pattern(regexp = "^[A-Za-z0-9._-]{3,50}$",
                message = "3-50 ký tự: chữ, số, dấu chấm, gạch dưới hoặc gạch ngang") String username,
        @NotBlank @Email @Size(max = 254) String email,
        @NotBlank @Size(min = 8, max = 72, message = "Mật khẩu phải từ 8 đến 72 ký tự") String password,
        @NotBlank @Size(max = 100) String fullName) {

    @Override
    public String toString() {
        return "RegisterRequest[username=" + username + ", email=" + email + ", password=***]";
    }
}
