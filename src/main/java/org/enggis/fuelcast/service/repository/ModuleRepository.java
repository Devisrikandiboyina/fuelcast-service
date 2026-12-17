package org.enggis.fuelcast.service.repository;

import org.enggis.fuelcast.service.entity.ModuleEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ModuleRepository extends JpaRepository<ModuleEntity, UUID> {
    Optional<ModuleEntity> findByModuleKeyIgnoreCaseAndTenantIdAndIsDeletedFalse(String moduleKey, String tenantId);
    Optional<ModuleEntity> findByIdAndTenantIdAndIsDeletedFalse(UUID id, String tenantId);
    List<ModuleEntity> findAllByTenantIdAndIsDeletedFalseOrderByDisplayOrderAsc(String tenantId);
    List<ModuleEntity> findAllByTenantIdAndIsActiveTrueAndIsDeletedFalseOrderByDisplayOrderAsc(String tenantId);
}

