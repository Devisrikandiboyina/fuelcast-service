package org.enggis.fuelcast.service.repository;

import org.enggis.fuelcast.service.entity.DistributorInvoiceEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DistributorInvoiceRepository extends JpaRepository<DistributorInvoiceEntity, UUID> {
    List<DistributorInvoiceEntity> findAllByTenantIdAndIsDeletedFalseOrderByDueDateDesc(String tenantId);
    Optional<DistributorInvoiceEntity> findByIdAndTenantIdAndIsDeletedFalse(UUID id, String tenantId);
    boolean existsByDistributorIdAndBillingMonthAndTenantIdAndIsDeletedFalse(UUID distributorId, String billingMonth, String tenantId);
}

