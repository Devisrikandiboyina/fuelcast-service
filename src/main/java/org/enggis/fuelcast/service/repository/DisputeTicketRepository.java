package org.enggis.fuelcast.service.repository;

import org.enggis.fuelcast.service.entity.DisputeTicketEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DisputeTicketRepository extends JpaRepository<DisputeTicketEntity, UUID> {
    List<DisputeTicketEntity> findAllByDistributorIdAndTenantIdAndIsDeletedFalseOrderByCreatedAtDesc(UUID distributorId, String tenantId);
    List<DisputeTicketEntity> findAllByRetailerIdAndTenantIdAndIsDeletedFalseOrderByCreatedAtDesc(UUID retailerId, String tenantId);
    Optional<DisputeTicketEntity> findByIdAndDistributorIdAndTenantIdAndIsDeletedFalse(UUID id, UUID distributorId, String tenantId);
}

