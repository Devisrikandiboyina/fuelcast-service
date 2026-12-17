package org.enggis.fuelcast.service.repository;

import org.enggis.fuelcast.service.entity.TenantEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface TenantRepository extends JpaRepository<TenantEntity, UUID> {
    Optional<TenantEntity> findByTenantCodeAndIsDeletedFalse(String tenantCode);
    boolean existsByTenantCodeAndIsDeletedFalse(String tenantCode);
}

