package org.enggis.fuelcast.service.repository;

import org.enggis.fuelcast.service.entity.UserPermissionEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface UserPermissionRepository extends JpaRepository<UserPermissionEntity, UUID> {

    @Query("""
            SELECT up.permission.permissionKey
            FROM UserPermissionEntity up
            WHERE up.user.id = :userId
              AND up.tenantId = :tenantId
              AND up.isDeleted = false
              AND up.permission.isDeleted = false
              AND up.permission.isActive = true
            """)
    List<String> findPermissionKeysByUserId(@Param("userId") UUID userId, @Param("tenantId") String tenantId);

    List<UserPermissionEntity> findAllByUserIdAndTenantIdAndIsDeletedFalse(UUID userId, String tenantId);
}

