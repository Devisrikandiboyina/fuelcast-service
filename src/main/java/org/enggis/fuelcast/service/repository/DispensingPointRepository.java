package org.enggis.fuelcast.service.repository;

import org.enggis.fuelcast.service.entity.DispensingPointEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DispensingPointRepository extends JpaRepository<DispensingPointEntity, UUID> {
    List<DispensingPointEntity> findAllByStationIdAndTenantIdAndIsDeletedFalse(UUID stationId, String tenantId);
    List<DispensingPointEntity> findAllByTankIdAndTenantIdAndIsDeletedFalse(UUID tankId, String tenantId);
    Optional<DispensingPointEntity> findByIdAndStationIdAndTenantIdAndIsDeletedFalse(UUID id, UUID stationId, String tenantId);
    Optional<DispensingPointEntity> findByIdAndTenantIdAndIsDeletedFalse(UUID id, String tenantId);

    List<DispensingPointEntity> findAllByPumpId(UUID pumpId);

    List<DispensingPointEntity> findAllByPumpIsNullAndDispensingUnitNameIsNotNull();
}
