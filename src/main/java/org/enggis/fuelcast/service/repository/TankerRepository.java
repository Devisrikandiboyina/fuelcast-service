package org.enggis.fuelcast.service.repository;

import org.enggis.fuelcast.service.entity.TankerEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TankerRepository extends JpaRepository<TankerEntity, UUID> {
    List<TankerEntity> findAllByDistributorIdAndTenantIdAndIsDeletedFalse(UUID distributorId, String tenantId);
    Optional<TankerEntity> findByIdAndDistributorIdAndTenantIdAndIsDeletedFalse(UUID id, UUID distributorId, String tenantId);
    boolean existsByRegistrationNumberIgnoreCaseAndTenantIdAndIsDeletedFalse(String registrationNumber, String tenantId);
}

