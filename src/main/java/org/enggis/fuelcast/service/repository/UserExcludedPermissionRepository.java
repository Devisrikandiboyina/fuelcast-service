package org.enggis.fuelcast.service.repository;

import org.enggis.fuelcast.service.entity.UserExcludedPermissionEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface UserExcludedPermissionRepository extends JpaRepository<UserExcludedPermissionEntity, UUID> {

    @Query("""
            SELECT uep.permission.permissionKey
            FROM UserExcludedPermissionEntity uep
            WHERE uep.user.id = :userId
              AND uep.tenantId = :tenantId
              AND uep.isDeleted = false
              AND uep.permission.isDeleted = false
            """)
    List<String> findExcludedPermissionKeysByUserId(@Param("userId") UUID userId, @Param("tenantId") String tenantId);

    List<UserExcludedPermissionEntity> findAllByUserIdAndTenantIdAndIsDeletedFalse(UUID userId, String tenantId);
}

