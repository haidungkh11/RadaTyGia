package vn.radartygia.permission.service.impl;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.radartygia.audit.entity.AuditAction;
import vn.radartygia.audit.service.AuditService;
import vn.radartygia.permission.dto.PermissionMatrixResponse;
import vn.radartygia.permission.dto.PermissionMatrixResponse.PermissionInfo;
import vn.radartygia.permission.dto.PermissionMatrixResponse.RoleGrants;
import vn.radartygia.permission.entity.Permission;
import vn.radartygia.permission.entity.RolePermission;
import vn.radartygia.permission.repository.RolePermissionRepository;
import vn.radartygia.permission.service.PermissionService;
import vn.radartygia.shared.web.ApiException;
import vn.radartygia.user.entity.Role;

@Service
public class PermissionServiceImpl implements PermissionService {

    private final RolePermissionRepository repository;
    private final AuditService auditService;

    public PermissionServiceImpl(RolePermissionRepository repository, AuditService auditService) {
        this.repository = repository;
        this.auditService = auditService;
    }

    @Override
    @Transactional(readOnly = true)
    public Set<Permission> permissionsOf(Role role) {
        if (role.isHeadOffice()) {
            return EnumSet.allOf(Permission.class);
        }
        EnumSet<Permission> result = EnumSet.noneOf(Permission.class);
        for (String code : repository.findPermissionCodesByRole(role.name())) {
            Arrays.stream(Permission.values())
                    .filter(p -> p.name().equals(code) && p.grantable())
                    .findFirst()
                    .ifPresent(result::add);
        }
        return result;
    }

    @Override
    @Transactional(readOnly = true)
    public PermissionMatrixResponse matrix() {
        List<PermissionInfo> catalog = Arrays.stream(Permission.values()).map(PermissionInfo::from).toList();
        List<RoleGrants> roles = Arrays.stream(Role.values()).map(this::grantsOf).toList();
        return new PermissionMatrixResponse(catalog, roles);
    }

    @Override
    @Transactional
    public RoleGrants updateRole(Role role, Set<Permission> permissions) {
        if (role.isHeadOffice()) {
            throw new ApiException(HttpStatus.CONFLICT, "ROLE_NOT_EDITABLE",
                    "Vai trò Trụ sở chính luôn có toàn bộ chức năng và không thể chỉnh sửa.");
        }
        Set<Permission> nonGrantable = permissions.stream().filter(p -> !p.grantable()).collect(Collectors.toSet());
        if (!nonGrantable.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "PERMISSION_NOT_GRANTABLE",
                    "Không thể cấp quyền chỉ dành cho Trụ sở chính: " + codes(nonGrantable));
        }
        Set<Permission> before = permissionsOf(role);
        repository.deleteByRole(role.name());
        repository.flush();
        repository.saveAll(permissions.stream().map(p -> new RolePermission(role.name(), p.name())).toList());
        auditService.record(AuditAction.ROLE_PERMISSIONS_UPDATED, "ROLE", role.name(), role.name(),
                "Trước: [" + codes(before) + "] → Sau: [" + codes(permissions) + "]");
        return grantsOf(role);
    }

    private RoleGrants grantsOf(Role role) {
        List<String> codes = permissionsOf(role).stream().map(Enum::name).sorted().toList();
        return new RoleGrants(role, role.label(), !role.isHeadOffice(), codes);
    }

    private static String codes(Set<Permission> permissions) {
        return permissions.stream().map(Enum::name).sorted().collect(Collectors.joining(", "));
    }
}
