package org.enggis.fuelcast.service.repository;

import org.enggis.fuelcast.service.entity.PermissionEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PermissionRepository extends JpaRepository<PermissionEntity, UUID> {
    Optional<PermissionEntity> findByPermissionKeyAndTenantIdAndIsDeletedFalse(String permissionKey, String tenantId);
    Optional<PermissionEntity> findByIdAndTenantIdAndIsDeletedFalse(UUID id, String tenantId);
    List<PermissionEntity> findAllByTenantIdAndIsDeletedFalse(String tenantId);
    List<PermissionEntity> findAllByTenantIdAndFeatureNameIgnoreCaseAndIsDeletedFalse(String tenantId, String featureName);
}

