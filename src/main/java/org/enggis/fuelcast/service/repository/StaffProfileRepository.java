package org.enggis.fuelcast.service.repository;

import org.enggis.fuelcast.service.entity.StaffProfileEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface StaffProfileRepository extends JpaRepository<StaffProfileEntity, UUID> {
    Optional<StaffProfileEntity> findByIdAndRetailerIdAndTenantIdAndIsDeletedFalse(UUID id, UUID retailerId, String tenantId);
    Optional<StaffProfileEntity> findByUserIdAndTenantIdAndIsDeletedFalse(UUID userId, String tenantId);
    List<StaffProfileEntity> findAllByRetailerIdAndTenantIdAndIsDeletedFalse(UUID retailerId, String tenantId);
    List<StaffProfileEntity> findAllByStationIdAndTenantIdAndIsDeletedFalse(UUID stationId, String tenantId);
    boolean existsByEmployeeCodeIgnoreCaseAndTenantIdAndIsDeletedFalse(String employeeCode, String tenantId);
}

