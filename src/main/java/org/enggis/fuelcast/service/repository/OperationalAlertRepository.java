package org.enggis.fuelcast.service.repository;

import org.enggis.fuelcast.service.entity.OperationalAlertEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface OperationalAlertRepository extends JpaRepository<OperationalAlertEntity, UUID> {
    List<OperationalAlertEntity> findAllByDistributorIdAndTenantIdAndIsDeletedFalseOrderByCreatedAtDesc(UUID distributorId, String tenantId);
    List<OperationalAlertEntity> findAllByDistributorIdAndTenantIdAndResolvedFalseAndIsDeletedFalseOrderByCreatedAtDesc(UUID distributorId, String tenantId);
    List<OperationalAlertEntity> findAllByStationIdInAndTenantIdAndIsDeletedFalseOrderByCreatedAtDesc(List<UUID> stationIds, String tenantId);
    /** Low-stock alerts only; other alerts about the same tank carry a category. */
    List<OperationalAlertEntity> findAllByTankIdAndCategoryIsNullAndResolvedFalseAndIsDeletedFalse(UUID tankId);
    List<OperationalAlertEntity> findAllByReferenceIdAndResolvedFalseAndIsDeletedFalse(UUID referenceId);
    Optional<OperationalAlertEntity> findByIdAndDistributorIdAndTenantIdAndIsDeletedFalse(UUID id, UUID distributorId, String tenantId);
}

