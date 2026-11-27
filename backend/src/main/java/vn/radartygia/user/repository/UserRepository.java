package vn.radartygia.user.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import vn.radartygia.user.entity.Role;
import vn.radartygia.user.entity.UserStatus;
import vn.radartygia.user.entity.User;

public interface UserRepository extends JpaRepository<User, Long>, JpaSpecificationExecutor<User> {

    Optional<User> findByUsername(String username);

    boolean existsByUsername(String username);

    boolean existsByEmail(String email);

    boolean existsByEmailAndIdNot(String email, Long id);

    List<User> findByRoleAndBranchIdAndStatusOrderByFullNameAsc(Role role, Long branchId, UserStatus status);

    long countByRoleInAndStatus(Collection<Role> roles, UserStatus status);
}
