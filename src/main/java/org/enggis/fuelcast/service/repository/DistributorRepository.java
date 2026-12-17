package org.enggis.fuelcast.service.repository;

import org.enggis.fuelcast.service.entity.DistributorEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DistributorRepository extends JpaRepository<DistributorEntity, UUID> {
    Optional<DistributorEntity> findByIdAndTenantIdAndIsDeletedFalse(UUID id, String tenantId);
    Optional<DistributorEntity> findByOwnerUserIdAndTenantIdAndIsDeletedFalse(UUID ownerUserId, String tenantId);
    List<DistributorEntity> findAllByTenantIdAndIsDeletedFalse(String tenantId);
}

