package org.enggis.fuelcast.service.repository;

import org.enggis.fuelcast.service.entity.PhysicalReconciliationEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface PhysicalReconciliationRepository extends JpaRepository<PhysicalReconciliationEntity, UUID> {
    List<PhysicalReconciliationEntity> findAllByStationIdAndTenantIdAndIsDeletedFalseOrderByMeasuredAtDesc(UUID stationId, String tenantId);
}

