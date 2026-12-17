package org.enggis.fuelcast.service.repository;

import org.enggis.fuelcast.service.entity.HolidaySurgeRuleEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface HolidaySurgeRuleRepository extends JpaRepository<HolidaySurgeRuleEntity, UUID> {
    List<HolidaySurgeRuleEntity> findAllByTenantIdAndIsDeletedFalseOrderByStartDateAsc(String tenantId);
    Optional<HolidaySurgeRuleEntity> findByIdAndTenantIdAndIsDeletedFalse(UUID id, String tenantId);
}

