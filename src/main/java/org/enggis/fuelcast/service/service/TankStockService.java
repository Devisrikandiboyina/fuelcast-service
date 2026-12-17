package org.enggis.fuelcast.service.service;

import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import lombok.RequiredArgsConstructor;
import org.enggis.fuelcast.service.entity.FuelTankEntity;
import org.enggis.fuelcast.service.entity.InventoryLedgerEntryEntity;
import org.enggis.fuelcast.service.enums.LedgerMovementType;
import org.enggis.fuelcast.service.repository.InventoryLedgerEntryRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** The one place that changes a tank's book stock for shift activity, always with a matching ledger entry. */
@Service
@RequiredArgsConstructor
public class TankStockService {

    private final EntityManager entityManager;
    private final InventoryLedgerEntryRepository ledgerRepository;

    /** Locks the tank row first, so nozzles that close together on one tank cannot overwrite each other. */
    @Transactional
    public FuelTankEntity post(FuelTankEntity tankRef, LedgerMovementType type, BigDecimal deltaLiters,
            UUID referenceId, String notes) {
        entityManager.flush();
        FuelTankEntity tank = entityManager.find(FuelTankEntity.class, tankRef.getId());
        entityManager.refresh(tank, LockModeType.PESSIMISTIC_WRITE);
        BigDecimal balance = tank.getCurrentVolumeLiters().add(deltaLiters).max(BigDecimal.ZERO);
        tank.setCurrentVolumeLiters(balance);
        tank.setLastDipSyncAt(Instant.now());
        ledgerRepository.save(InventoryLedgerEntryEntity.builder()
                .station(tank.getStation())
                .tank(tank)
                .movementType(type)
                .quantityDeltaLiters(deltaLiters)
                .balanceAfterLiters(balance)
                .referenceId(referenceId)
                .notes(notes)
                .occurredAt(Instant.now())
                .tenantId(tank.getTenantId())
                .build());
        return tank;
    }
}
