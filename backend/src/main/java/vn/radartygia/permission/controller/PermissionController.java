package vn.radartygia.permission.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.radartygia.permission.dto.PermissionMatrixResponse;
import vn.radartygia.permission.dto.UpdateRolePermissionsRequest;
import vn.radartygia.permission.service.PermissionService;
import vn.radartygia.user.entity.Role;

@RestController
@RequestMapping("/api/v1/permissions")
@Tag(name = "Permissions")
@SecurityRequirement(name = "bearerAuth")
public class PermissionController {

    private final PermissionService permissionService;

    public PermissionController(PermissionService permissionService) {
        this.permissionService = permissionService;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('ROLE_PERMISSION_MANAGE')")
    @Operation(summary = "Danh mục quyền và ma trận phân quyền theo role")
    public PermissionMatrixResponse matrix() {
        return permissionService.matrix();
    }

    @PutMapping("/roles/{role}")
    @PreAuthorize("hasAuthority('ROLE_PERMISSION_MANAGE')")
    @Operation(summary = "Cập nhật toàn bộ quyền của một role (CN/KH)")
    public PermissionMatrixResponse.RoleGrants update(@PathVariable Role role,
            @Valid @RequestBody UpdateRolePermissionsRequest request) {
        return permissionService.updateRole(role, request.permissions());
    }
}
