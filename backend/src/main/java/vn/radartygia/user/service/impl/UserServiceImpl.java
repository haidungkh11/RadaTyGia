package vn.radartygia.user.service.impl;

import java.time.Clock;
import java.time.Instant;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.radartygia.audit.entity.AuditAction;
import vn.radartygia.audit.service.AuditService;
import vn.radartygia.branch.entity.Branch;
import vn.radartygia.branch.service.BranchService;
import vn.radartygia.identity.repository.RefreshTokenRepository;
import vn.radartygia.permission.service.PermissionService;
import vn.radartygia.shared.web.ApiException;
import vn.radartygia.shared.web.PageResponse;
import vn.radartygia.user.dto.ChangePasswordRequest;
import vn.radartygia.user.dto.CreateUserRequest;
import vn.radartygia.user.dto.CurrentUserResponse;
import vn.radartygia.user.dto.RegisterRequest;
import vn.radartygia.user.dto.UpdateUserRequest;
import vn.radartygia.user.dto.UserRef;
import vn.radartygia.user.dto.UserResponse;
import vn.radartygia.user.dto.UserSearchCriteria;
import vn.radartygia.user.entity.Role;
import vn.radartygia.user.entity.User;
import vn.radartygia.user.entity.UserStatus;
import vn.radartygia.user.repository.UserRepository;
import vn.radartygia.user.repository.UserSpecifications;
import vn.radartygia.user.service.UserService;

@Service
public class UserServiceImpl implements UserService {

    private static final Logger log = LoggerFactory.getLogger(UserServiceImpl.class);
    private static final String TARGET_USER = "USER";
    private static final Set<Role> HEAD_OFFICE = EnumSet.of(Role.TSC_NHAP, Role.TSC_DUYET);

    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PermissionService permissionService;
    private final AuditService auditService;
    private final BranchService branchService;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;

    public UserServiceImpl(UserRepository userRepository, RefreshTokenRepository refreshTokenRepository,
            PermissionService permissionService, AuditService auditService, BranchService branchService,
            PasswordEncoder passwordEncoder, Clock clock) {
        this.userRepository = userRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.permissionService = permissionService;
        this.auditService = auditService;
        this.branchService = branchService;
        this.passwordEncoder = passwordEncoder;
        this.clock = clock;
    }

    // ---------------------------------------------------------------- creation

    @Override
    @Transactional
    public UserResponse register(RegisterRequest request) {
        User user = insert(request.username(), request.email(), request.password(), request.fullName(), Role.KH);
        auditService.recordAs(user.getUsername(), AuditAction.USER_REGISTERED, TARGET_USER, id(user),
                user.getUsername(), "Quyền: KH");
        return UserResponse.from(user);
    }

    @Override
    @Transactional
    public UserResponse createWithRole(String username, String email, String rawPassword, String fullName, Role role) {
        User user = insert(username, email, rawPassword, fullName, role);
        auditService.record(AuditAction.USER_CREATED, TARGET_USER, id(user), user.getUsername(),
                "Khởi tạo hệ thống, quyền: " + role);
        return UserResponse.from(user);
    }

    @Override
    @Transactional
    public UserResponse create(CreateUserRequest request, String actorUsername) {
        User actor = actor(actorUsername);
        if (request.role().isHeadOffice() && !actor.getRole().isHeadOffice()) {
            throw forbidden("Chỉ Trụ sở chính mới được tạo tài khoản Trụ sở chính.");
        }
        Branch branch = branchFor(request.role(), request.branchId());
        User user = insert(request.username(), request.email(), request.password(), request.fullName(), request.role());
        user.assignBranch(branch, now());
        auditService.record(AuditAction.USER_CREATED, TARGET_USER, id(user), user.getUsername(),
                "Vai trò: " + user.getRole() + branchSuffix(branch));
        return UserResponse.from(user);
    }

    // ---------------------------------------------------------------- queries

    @Override
    @Transactional(readOnly = true)
    public boolean existsByUsername(String username) {
        return userRepository.existsByUsername(normalize(username));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<UserRef> findRef(String username) {
        return userRepository.findByUsername(normalize(username)).map(UserRef::from);
    }

    @Override
    @Transactional(readOnly = true)
    public java.util.List<UserRef> activeUsers(Role role, Long branchId) {
        return userRepository.findByRoleAndBranchIdAndStatusOrderByFullNameAsc(role, branchId, UserStatus.ACTIVE)
                .stream().map(UserRef::from).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<UserRef> findRef(Long id) {
        return userRepository.findById(id).map(UserRef::from);
    }

    @Override
    @Transactional(readOnly = true)
    public CurrentUserResponse currentUser(String username) {
        User user = userRepository.findByUsername(normalize(username)).orElseThrow(UserServiceImpl::notFound);
        return CurrentUserResponse.from(user, permissionService.permissionsOf(user.getRole()));
    }

    @Override
    @Transactional(readOnly = true)
    public UserResponse get(Long id) {
        return UserResponse.from(load(id));
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<UserResponse> search(UserSearchCriteria criteria, Pageable pageable) {
        return PageResponse.from(userRepository.findAll(UserSpecifications.matching(criteria), pageable),
                UserResponse::from);
    }

    // ---------------------------------------------------------------- administration

    @Override
    @Transactional
    public UserResponse update(Long id, UpdateUserRequest request, String actorUsername) {
        User target = load(id);
        assertMayManage(actor(actorUsername), target);
        String before = target.getFullName() + " <" + target.getEmail() + ">";
        applyInfo(target, request);
        auditService.record(AuditAction.USER_UPDATED, TARGET_USER, id(target), target.getUsername(),
                before + " → " + target.getFullName() + " <" + target.getEmail() + ">");
        return UserResponse.from(target);
    }

    @Override
    @Transactional
    public UserResponse changeRole(Long id, Role role, Long branchId, String actorUsername) {
        User actor = actor(actorUsername);
        User target = load(id);
        if (isSelf(actor, target)) {
            throw conflict("CANNOT_CHANGE_OWN_ROLE", "Không thể tự thay đổi quyền của chính mình.");
        }
        assertMayManage(actor, target);
        if (role.isHeadOffice() && !actor.getRole().isHeadOffice()) {
            throw forbidden("Chỉ Trụ sở chính mới được cấp vai trò Trụ sở chính.");
        }
        Branch branch = branchFor(role, branchId);
        Role previous = target.getRole();
        Branch previousBranch = target.getBranch();
        if (previous != role || !sameBranch(previousBranch, branch)) {
            if (previous.isHeadOffice() && !role.isHeadOffice()) {
                assertNotLastActiveHeadOffice(target);
            }
            target.changeRole(role, now());
            target.assignBranch(branch, now());
            // Refresh tokens are revoked so the next refresh re-reads the role; access checks already use the DB.
            refreshTokenRepository.revokeAllForUser(target.getId(), now());
            auditService.record(AuditAction.USER_ROLE_CHANGED, TARGET_USER, id(target), target.getUsername(),
                    previous + branchSuffix(previousBranch) + " → " + role + branchSuffix(branch));
        }
        return UserResponse.from(target);
    }

    @Override
    @Transactional
    public UserResponse lock(Long id, String actorUsername) {
        User actor = actor(actorUsername);
        User target = load(id);
        if (isSelf(actor, target)) {
            throw conflict("CANNOT_LOCK_SELF", "Không thể tự khóa tài khoản của chính mình.");
        }
        assertMayManage(actor, target);
        if (target.isActive()) {
            if (target.getRole().isHeadOffice()) {
                assertNotLastActiveHeadOffice(target);
            }
            target.lock(now());
            refreshTokenRepository.revokeAllForUser(target.getId(), now());
            auditService.record(AuditAction.USER_LOCKED, TARGET_USER, id(target), target.getUsername(), null);
        }
        return UserResponse.from(target);
    }

    @Override
    @Transactional
    public UserResponse unlock(Long id, String actorUsername) {
        User target = load(id);
        assertMayManage(actor(actorUsername), target);
        if (!target.isActive()) {
            target.unlock(now());
            auditService.record(AuditAction.USER_UNLOCKED, TARGET_USER, id(target), target.getUsername(), null);
        }
        return UserResponse.from(target);
    }

    @Override
    @Transactional
    public void resetPassword(Long id, String newPassword, String actorUsername) {
        User target = load(id);
        assertMayManage(actor(actorUsername), target);
        target.changePasswordHash(passwordEncoder.encode(newPassword), now());
        refreshTokenRepository.revokeAllForUser(target.getId(), now());
        auditService.record(AuditAction.USER_PASSWORD_RESET, TARGET_USER, id(target), target.getUsername(),
                "Các phiên đăng nhập đã bị thu hồi");
    }

    // ---------------------------------------------------------------- self-service

    @Override
    @Transactional
    public CurrentUserResponse updateProfile(String username, UpdateUserRequest request) {
        User user = actor(username);
        applyInfo(user, request);
        auditService.record(AuditAction.PROFILE_UPDATED, TARGET_USER, id(user), user.getUsername(), null);
        return CurrentUserResponse.from(user, permissionService.permissionsOf(user.getRole()));
    }

    @Override
    @Transactional
    public void changeOwnPassword(String username, ChangePasswordRequest request) {
        User user = actor(username);
        if (!passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "WRONG_CURRENT_PASSWORD", "Mật khẩu hiện tại không đúng.");
        }
        user.changePasswordHash(passwordEncoder.encode(request.newPassword()), now());
        refreshTokenRepository.revokeAllForUser(user.getId(), now());
        auditService.record(AuditAction.PASSWORD_CHANGED, TARGET_USER, id(user), user.getUsername(),
                "Các phiên đăng nhập đã bị thu hồi");
    }

    // ---------------------------------------------------------------- helpers

    private User insert(String username, String email, String rawPassword, String fullName, Role role) {
        String normalizedUsername = normalize(username);
        String normalizedEmail = normalize(email);
        if (userRepository.existsByUsername(normalizedUsername)) {
            throw conflict("USERNAME_TAKEN", "Tên đăng nhập đã tồn tại.");
        }
        if (userRepository.existsByEmail(normalizedEmail)) {
            throw conflict("EMAIL_TAKEN", "Email đã được sử dụng.");
        }
        User saved = userRepository.save(new User(normalizedUsername, normalizedEmail,
                passwordEncoder.encode(rawPassword), fullName.strip(), role, now()));
        log.info("User created: id={} role={}", saved.getId(), saved.getRole());
        return saved;
    }

    private void applyInfo(User user, UpdateUserRequest request) {
        String email = normalize(request.email());
        if (userRepository.existsByEmailAndIdNot(email, user.getId())) {
            throw conflict("EMAIL_TAKEN", "Email đã được sử dụng.");
        }
        user.updateInfo(request.fullName().strip(), email, now());
    }

    /** Non-head-office actors (even with USER_* permissions) can never act on head-office accounts. */
    private static void assertMayManage(User actor, User target) {
        if (target.getRole().isHeadOffice() && !actor.getRole().isHeadOffice()) {
            throw forbidden("Chỉ Trụ sở chính mới được thao tác trên tài khoản Trụ sở chính.");
        }
    }

    private void assertNotLastActiveHeadOffice(User target) {
        if (target.isActive() && userRepository.countByRoleInAndStatus(HEAD_OFFICE, UserStatus.ACTIVE) <= 1) {
            throw conflict("LAST_TSC",
                    "Không thể khóa hoặc hạ quyền tài khoản Trụ sở chính cuối cùng đang hoạt động.");
        }
    }

    /** RM / LD_CN need an active branch; other roles never keep one. */
    private Branch branchFor(Role role, Long branchId) {
        if (!role.requiresBranch()) {
            return null;
        }
        if (branchId == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "BRANCH_REQUIRED",
                    "Vai trò " + role.label() + " phải gắn với một chi nhánh.");
        }
        return branchService.requireActive(branchId);
    }

    private static boolean sameBranch(Branch a, Branch b) {
        return a == null ? b == null : b != null && a.getId().equals(b.getId());
    }

    private static String branchSuffix(Branch branch) {
        return branch == null ? "" : " (" + branch.getCode() + ")";
    }

    private User actor(String username) {
        return userRepository.findByUsername(normalize(username)).orElseThrow(UserServiceImpl::notFound);
    }

    private User load(Long id) {
        return userRepository.findById(id).orElseThrow(UserServiceImpl::notFound);
    }

    private static boolean isSelf(User actor, User target) {
        return actor.getId().equals(target.getId());
    }

    private Instant now() {
        return clock.instant();
    }

    private static String id(User user) {
        return String.valueOf(user.getId());
    }

    private static String normalize(String value) {
        return value.strip().toLowerCase(Locale.ROOT);
    }

    private static ApiException notFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "USER_NOT_FOUND", "Không tìm thấy người dùng.");
    }

    private static ApiException conflict(String code, String message) {
        return new ApiException(HttpStatus.CONFLICT, code, message);
    }

    private static ApiException forbidden(String message) {
        return new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", message);
    }
}
