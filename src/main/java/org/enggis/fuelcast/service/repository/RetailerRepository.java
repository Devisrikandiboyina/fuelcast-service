package org.enggis.fuelcast.service.repository;

import org.enggis.fuelcast.service.entity.RetailerEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RetailerRepository extends JpaRepository<RetailerEntity, UUID> {
    Optional<RetailerEntity> findByIdAndDistributorIdAndTenantIdAndIsDeletedFalse(UUID id, UUID distributorId, String tenantId);
    Optional<RetailerEntity> findByIdAndTenantIdAndIsDeletedFalse(UUID id, String tenantId);
    Optional<RetailerEntity> findByOwnerUserIdAndTenantIdAndIsDeletedFalse(UUID ownerUserId, String tenantId);
    List<RetailerEntity> findAllByDistributorIdAndTenantIdAndIsDeletedFalse(UUID distributorId, String tenantId);
    List<RetailerEntity> findAllByTenantIdAndIsDeletedFalse(String tenantId);
    long countByDistributorIdAndTenantIdAndIsDeletedFalse(UUID distributorId, String tenantId);
}
