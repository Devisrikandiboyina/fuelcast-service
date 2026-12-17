package org.enggis.fuelcast.service.repository;

import org.enggis.fuelcast.service.entity.ApplicationLogEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface ApplicationLogRepository extends JpaRepository<ApplicationLogEntity, UUID> {
    Page<ApplicationLogEntity> findAllByTenantIdOrderByTimestampDesc(String tenantId, Pageable pageable);
    Page<ApplicationLogEntity> findAllByTenantIdAndModuleOrderByTimestampDesc(String tenantId, String module, Pageable pageable);
}

