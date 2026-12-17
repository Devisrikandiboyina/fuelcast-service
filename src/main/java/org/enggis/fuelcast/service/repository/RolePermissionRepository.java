package org.enggis.fuelcast.service.repository;

import org.enggis.fuelcast.service.entity.RoleEntity;
import org.enggis.fuelcast.service.entity.RolePermissionEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface RolePermissionRepository extends JpaRepository<RolePermissionEntity, UUID> {

    @Query("""
            SELECT rp.permission.permissionKey
            FROM RolePermissionEntity rp
            WHERE rp.role = :role
              AND rp.tenantId = :tenantId
              AND rp.isDeleted = false
              AND rp.permission.isDeleted = false
              AND rp.permission.isActive = true
            """)
    List<String> findPermissionKeysByRole(@Param("role") RoleEntity role, @Param("tenantId") String tenantId);

    List<RolePermissionEntity> findAllByRoleIdAndTenantIdAndIsDeletedFalse(UUID roleId, String tenantId);
}

