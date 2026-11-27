package vn.radartygia.permission.repository;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.radartygia.permission.entity.RolePermission;

public interface RolePermissionRepository extends JpaRepository<RolePermission, RolePermission.Key> {

    @Query("select rp.id.permission from RolePermission rp where rp.id.role = :role")
    List<String> findPermissionCodesByRole(@Param("role") String role);

    @Modifying
    @Query("delete from RolePermission rp where rp.id.role = :role")
    int deleteByRole(@Param("role") String role);
}
