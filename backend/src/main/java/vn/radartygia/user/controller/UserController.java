package vn.radartygia.user.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import java.util.Map;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.radartygia.shared.web.ApiException;
import vn.radartygia.shared.web.PageResponse;
import vn.radartygia.user.dto.ChangePasswordRequest;
import vn.radartygia.user.dto.CreateUserRequest;
import vn.radartygia.user.dto.CurrentUserResponse;
import vn.radartygia.user.dto.ResetPasswordRequest;
import vn.radartygia.user.dto.UpdateRoleRequest;
import vn.radartygia.user.dto.UpdateUserRequest;
import vn.radartygia.user.dto.UserResponse;
import vn.radartygia.user.dto.UserSearchCriteria;
import vn.radartygia.user.entity.Role;
import vn.radartygia.user.entity.UserStatus;
import vn.radartygia.user.service.UserService;

@RestController
@RequestMapping("/api/v1/users")
@Validated
@Tag(name = "Users")
@SecurityRequirement(name = "bearerAuth")
public class UserController {

    /** Whitelisted sort fields (API name → entity attribute). */
    private static final Map<String, String> SORTABLE = Map.of(
            "username", "username", "fullName", "fullName", "email", "email",
            "role", "role", "status", "status", "createdAt", "createdAt");

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    // ---------------------------------------------------------------- self-service

    @GetMapping("/me")
    @Operation(summary = "Người dùng đang đăng nhập kèm danh sách quyền")
    public CurrentUserResponse me(Authentication authentication) {
        return userService.currentUser(authentication.getName());
    }

    @PatchMapping("/me")
    @Operation(summary = "Cập nhật hồ sơ cá nhân (họ tên, email)")
    public CurrentUserResponse updateMe(@Valid @RequestBody UpdateUserRequest request, Authentication authentication) {
        return userService.updateProfile(authentication.getName(), request);
    }

    @PostMapping("/me/password")
    @Operation(summary = "Đổi mật khẩu cá nhân; mọi phiên đăng nhập bị thu hồi")
    public ResponseEntity<Void> changePassword(@Valid @RequestBody ChangePasswordRequest request,
            Authentication authentication) {
        userService.changeOwnPassword(authentication.getName(), request);
        return ResponseEntity.noContent().build();
    }

    // ---------------------------------------------------------------- administration

    @GetMapping
    @PreAuthorize("hasAuthority('USER_VIEW')")
    @Operation(summary = "Tìm kiếm người dùng (q: tên đăng nhập/email/họ tên; sort: field,asc|desc)")
    public PageResponse<UserResponse> search(
            @RequestParam(required = false) @Size(max = 100) String q,
            @RequestParam(required = false) Role role,
            @RequestParam(required = false) UserStatus status,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size,
            @RequestParam(defaultValue = "createdAt,desc") String sort) {
        return userService.search(new UserSearchCriteria(q, role, status), PageRequest.of(page, size, parseSort(sort)));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('USER_VIEW')")
    @Operation(summary = "Chi tiết người dùng")
    public UserResponse get(@PathVariable Long id) {
        return userService.get(id);
    }

    @PostMapping
    @PreAuthorize("hasAuthority('USER_CREATE')")
    @Operation(summary = "Tạo người dùng với quyền chỉ định")
    public ResponseEntity<UserResponse> create(@Valid @RequestBody CreateUserRequest request,
            Authentication authentication) {
        return ResponseEntity.status(HttpStatus.CREATED).body(userService.create(request, authentication.getName()));
    }

    @PatchMapping("/{id}")
    @PreAuthorize("hasAuthority('USER_UPDATE')")
    @Operation(summary = "Sửa họ tên, email")
    public UserResponse update(@PathVariable Long id, @Valid @RequestBody UpdateUserRequest request,
            Authentication authentication) {
        return userService.update(id, request, authentication.getName());
    }

    @PatchMapping("/{id}/role")
    @PreAuthorize("hasAuthority('USER_ROLE_ASSIGN')")
    @Operation(summary = "Đổi vai trò và chi nhánh của người dùng")
    public UserResponse changeRole(@PathVariable Long id, @Valid @RequestBody UpdateRoleRequest request,
            Authentication authentication) {
        return userService.changeRole(id, request.role(), request.branchId(), authentication.getName());
    }

    @PostMapping("/{id}/lock")
    @PreAuthorize("hasAuthority('USER_LOCK')")
    @Operation(summary = "Khóa tài khoản (thu hồi mọi phiên đăng nhập)")
    public UserResponse lock(@PathVariable Long id, Authentication authentication) {
        return userService.lock(id, authentication.getName());
    }

    @PostMapping("/{id}/unlock")
    @PreAuthorize("hasAuthority('USER_LOCK')")
    @Operation(summary = "Mở khóa tài khoản")
    public UserResponse unlock(@PathVariable Long id, Authentication authentication) {
        return userService.unlock(id, authentication.getName());
    }

    @PostMapping("/{id}/reset-password")
    @PreAuthorize("hasAuthority('USER_PASSWORD_RESET')")
    @Operation(summary = "Đặt lại mật khẩu (thu hồi mọi phiên đăng nhập)")
    public ResponseEntity<Void> resetPassword(@PathVariable Long id, @Valid @RequestBody ResetPasswordRequest request,
            Authentication authentication) {
        userService.resetPassword(id, request.newPassword(), authentication.getName());
        return ResponseEntity.noContent().build();
    }

    private static Sort parseSort(String sort) {
        String[] parts = sort.split(",", 2);
        String property = SORTABLE.get(parts[0].strip());
        if (property == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_SORT", "Trường sắp xếp không hợp lệ.");
        }
        boolean desc = parts.length > 1 && parts[1].strip().equalsIgnoreCase("desc");
        return Sort.by(desc ? Sort.Direction.DESC : Sort.Direction.ASC, property).and(Sort.by("id"));
    }
}
