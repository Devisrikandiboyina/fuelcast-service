package org.enggis.fuelcast.service.repository;

import org.enggis.fuelcast.service.entity.ShiftConfigEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ShiftConfigRepository extends JpaRepository<ShiftConfigEntity, UUID> {
    List<ShiftConfigEntity> findAllByStationIdAndTenantIdAndIsDeletedFalseOrderByStartTimeAsc(UUID stationId, String tenantId);
    Optional<ShiftConfigEntity> findByIdAndStationIdAndTenantIdAndIsDeletedFalse(UUID id, UUID stationId, String tenantId);
}

