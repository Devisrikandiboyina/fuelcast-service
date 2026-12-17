package org.enggis.fuelcast.service.repository;

import org.enggis.fuelcast.service.entity.InventoryLedgerEntryEntity;
import org.enggis.fuelcast.service.enums.LedgerMovementType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface InventoryLedgerEntryRepository extends JpaRepository<InventoryLedgerEntryEntity, UUID> {
    List<InventoryLedgerEntryEntity> findAllByTankIdAndTenantIdAndIsDeletedFalseOrderByOccurredAtDesc(UUID tankId, String tenantId);
    List<InventoryLedgerEntryEntity> findAllByStationIdAndTenantIdAndIsDeletedFalseOrderByOccurredAtDesc(UUID stationId, String tenantId);
    boolean existsByReferenceIdAndMovementTypeAndTenantIdAndIsDeletedFalse(UUID referenceId, LedgerMovementType movementType, String tenantId);
}

