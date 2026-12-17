package org.enggis.fuelcast.service.repository;

import org.enggis.fuelcast.service.entity.RoleEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface RoleRepository extends JpaRepository<RoleEntity, UUID> {
    Optional<RoleEntity> findByIdAndTenantIdAndIsDeletedFalse(UUID id, String tenantId);
    Optional<RoleEntity> findByNameIgnoreCaseAndTenantIdAndIsDeletedFalse(String name, String tenantId);
    Page<RoleEntity> findAllByTenantIdAndIsDeletedFalse(String tenantId, Pageable pageable);
    Page<RoleEntity> findAllByTenantIdAndNameContainingIgnoreCaseAndIsDeletedFalse(String tenantId, String name, Pageable pageable);
}

