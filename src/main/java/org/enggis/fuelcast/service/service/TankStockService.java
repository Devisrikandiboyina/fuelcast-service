package org.enggis.fuelcast.service.service;

import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import lombok.RequiredArgsConstructor;
import org.enggis.fuelcast.service.entity.FuelTankEntity;
import org.enggis.fuelcast.service.entity.InventoryLedgerEntryEntity;
import org.enggis.fuelcast.service.entity.TankSensorReadingEntity;
import org.enggis.fuelcast.service.enums.LedgerMovementType;
import org.enggis.fuelcast.service.repository.InventoryLedgerEntryRepository;
import org.enggis.fuelcast.service.repository.TankSensorReadingRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * The one place that changes a tank's level. Sales, deliveries and losses move it ({@link #post}); a measurement
 * replaces it ({@link #measure}). Manual dips are measurements today, and a sensor feed uses the same method.
 */
@Service
@RequiredArgsConstructor
public class TankStockService {

    private final EntityManager entityManager;
    private final InventoryLedgerEntryRepository ledgerRepository;
    private final TankSensorReadingRepository readingRepository;

    /**
     * Saves a dip or sensor reading and sets the tank to the measured volume. A reading that arrives late, after a newer
     * measurement, is kept in the history but does not move the level.
     */
    @Transactional
    public TankSensorReadingEntity measure(TankSensorReadingEntity reading) {
        FuelTankEntity tank = lock(reading.getTank());
        reading.setStation(tank.getStation());
        reading.setProbeCode(tank.getProbeCode());
        reading.setTenantId(tank.getTenantId());
        reading.setUllageLiters(tank.getCapacityLiters().subtract(reading.getMeasuredVolumeLiters()));
        TankSensorReadingEntity saved = readingRepository.save(reading);
        if (tank.getStockMeasuredAt() != null && tank.getStockMeasuredAt().isAfter(reading.getRecordedAt())) {
            return saved;
        }
        BigDecimal change = reading.getMeasuredVolumeLiters().subtract(tank.getCurrentVolumeLiters());
        tank.setCurrentVolumeLiters(reading.getMeasuredVolumeLiters());
        tank.setStockMeasuredAt(reading.getRecordedAt());
        tank.setLastDipSyncAt(reading.getRecordedAt());
        // A sensor reports all day, so only manual dips are listed as stock adjustments.
        if (TankDipService.MANUAL_DIP.equals(reading.getSensorSource()) && change.signum() != 0) {
            saveLedger(tank, LedgerMovementType.PHYSICAL_RECONCILIATION, change, saved.getId(), "Level set by manual dip");
        }
        return saved;
    }

    /** Locks the tank row first, so nozzles that close together on one tank cannot overwrite each other. */
    @Transactional
    public FuelTankEntity post(FuelTankEntity tankRef, LedgerMovementType type, BigDecimal deltaLiters,
            UUID referenceId, String notes) {
        FuelTankEntity tank = lock(tankRef);
        BigDecimal balance = tank.getCurrentVolumeLiters().add(deltaLiters).max(BigDecimal.ZERO);
        tank.setCurrentVolumeLiters(balance);
        tank.setLastDipSyncAt(Instant.now());
        saveLedger(tank, type, deltaLiters, referenceId, notes);
        return tank;
    }

    private FuelTankEntity lock(FuelTankEntity tankRef) {
        entityManager.flush();
        FuelTankEntity tank = entityManager.find(FuelTankEntity.class, tankRef.getId());
        entityManager.refresh(tank, LockModeType.PESSIMISTIC_WRITE);
        return tank;
    }

    private void saveLedger(FuelTankEntity tank, LedgerMovementType type, BigDecimal delta, UUID referenceId, String notes) {
        ledgerRepository.save(InventoryLedgerEntryEntity.builder()
                .station(tank.getStation())
                .tank(tank)
                .movementType(type)
                .quantityDeltaLiters(delta)
                .balanceAfterLiters(tank.getCurrentVolumeLiters())
                .referenceId(referenceId)
                .notes(notes)
                .occurredAt(Instant.now())
                .tenantId(tank.getTenantId())
                .build());
    }
}
