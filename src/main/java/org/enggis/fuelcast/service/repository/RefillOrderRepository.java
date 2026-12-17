package org.enggis.fuelcast.service.repository;

import org.enggis.fuelcast.service.entity.RefillOrderEntity;
import org.enggis.fuelcast.service.enums.RefillOrderStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RefillOrderRepository extends JpaRepository<RefillOrderEntity, UUID> {
    List<RefillOrderEntity> findAllByDistributorIdAndTenantIdAndIsDeletedFalseOrderByCreatedAtDesc(UUID distributorId, String tenantId);
    List<RefillOrderEntity> findAllByRetailerIdAndTenantIdAndIsDeletedFalseOrderByCreatedAtDesc(UUID retailerId, String tenantId);
    Optional<RefillOrderEntity> findByIdAndDistributorIdAndTenantIdAndIsDeletedFalse(UUID id, UUID distributorId, String tenantId);
    List<RefillOrderEntity> findAllByDistributorIdAndTenantIdAndScheduledDateBetweenAndIsDeletedFalse(
            UUID distributorId, String tenantId, LocalDate start, LocalDate end);
    long countByDistributorIdAndTenantIdAndStatusAndIsDeletedFalse(UUID distributorId, String tenantId, RefillOrderStatus status);
}

