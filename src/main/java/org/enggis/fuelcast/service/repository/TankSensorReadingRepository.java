package org.enggis.fuelcast.service.repository;

import org.enggis.fuelcast.service.entity.TankSensorReadingEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TankSensorReadingRepository extends JpaRepository<TankSensorReadingEntity, UUID> {
    List<TankSensorReadingEntity> findAllByTankIdAndTenantIdAndIsDeletedFalseOrderByRecordedAtDesc(UUID tankId, String tenantId);
    List<TankSensorReadingEntity> findAllByStationIdAndTenantIdAndIsDeletedFalseOrderByRecordedAtDesc(UUID stationId, String tenantId);

    Optional<TankSensorReadingEntity> findFirstByTankIdAndSensorSourceAndIsDeletedFalseOrderByRecordedAtDesc(UUID tankId, String source);

    Optional<TankSensorReadingEntity> findFirstByTankIdAndSensorSourceNotAndIsDeletedFalseOrderByRecordedAtDesc(UUID tankId, String source);

    List<TankSensorReadingEntity> findTop30ByRecordedByStaffIdAndIsDeletedFalseOrderByRecordedAtDesc(UUID staffProfileId);
}
