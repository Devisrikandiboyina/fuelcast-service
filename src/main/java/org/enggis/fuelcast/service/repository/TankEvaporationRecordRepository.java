package org.enggis.fuelcast.service.repository;

import jakarta.persistence.LockModeType;
import org.enggis.fuelcast.service.entity.TankEvaporationRecordEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

public interface TankEvaporationRecordRepository extends JpaRepository<TankEvaporationRecordEntity, UUID> {

    /** Locked, so that two people verifying together cannot take the same litres off the stock twice. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM TankEvaporationRecordEntity r WHERE r.id = :id AND r.tenantId = :tenantId AND r.isDeleted = false")
    Optional<TankEvaporationRecordEntity> findByIdForUpdate(@Param("id") UUID id, @Param("tenantId") String tenantId);

    Optional<TankEvaporationRecordEntity> findByTankIdAndBusinessDateAndIsDeletedFalse(UUID tankId, LocalDate businessDate);
}
