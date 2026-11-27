package vn.radartygia.user.service;

import java.util.Optional;
import org.springframework.data.domain.Pageable;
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

/**
 * User accounts. Permission checks (USER_*) happen in the controller; this service enforces the hierarchy rules:
 * only head office (TSC_NHAP / TSC_DUYET) may touch head-office accounts or grant head-office roles, RM / LD_CN must
 * have an active branch, nobody changes their own role or locks themselves, and the last active head-office account
 * can never be demoted or locked.
 */
public interface UserService {

    /** Self-service registration; always role KH. */
    UserResponse register(RegisterRequest request);

    /** Trusted internal creation (admin bootstrap); no actor checks. */
    UserResponse createWithRole(String username, String email, String rawPassword, String fullName, Role role);

    boolean existsByUsername(String username);

    /** The user by (case-insensitive) username, for other modules; empty when unknown. */
    Optional<UserRef> findRef(String username);

    /** Active users of a role in a branch (e.g. RMs for "người phụ trách"), by full name. */
    java.util.List<UserRef> activeUsers(Role role, Long branchId);

    /** The user by id, for other modules; empty when unknown. */
    Optional<UserRef> findRef(Long id);

    CurrentUserResponse currentUser(String username);

    UserResponse get(Long id);

    PageResponse<UserResponse> search(UserSearchCriteria criteria, Pageable pageable);

    UserResponse create(CreateUserRequest request, String actorUsername);

    UserResponse update(Long id, UpdateUserRequest request, String actorUsername);

    /** Assigns role and branch (branch required for RM / LD_CN, cleared otherwise). */
    UserResponse changeRole(Long id, Role role, Long branchId, String actorUsername);

    UserResponse lock(Long id, String actorUsername);

    UserResponse unlock(Long id, String actorUsername);

    void resetPassword(Long id, String newPassword, String actorUsername);

    CurrentUserResponse updateProfile(String username, UpdateUserRequest request);

    /** Verifies the current password, sets the new one and signs out every session of the user. */
    void changeOwnPassword(String username, ChangePasswordRequest request);
}
