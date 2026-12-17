package org.enggis.fuelcast.service.repository;

import org.enggis.fuelcast.service.entity.RefillOrderEntity;
import org.enggis.fuelcast.service.enums.RefillOrderStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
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
    /** Deliveries unloaded into a tank in the period from {@code from} up to, but not including, {@code to}. */
    List<RefillOrderEntity> findAllByTankIdAndStatusAndDeliveredAtGreaterThanEqualAndDeliveredAtLessThanAndIsDeletedFalse(
            UUID tankId, RefillOrderStatus status, Instant from, Instant to);
    long countByDistributorIdAndTenantIdAndStatusAndIsDeletedFalse(UUID distributorId, String tenantId, RefillOrderStatus status);
}

