package org.enggis.fuelcast.service.repository;

import org.enggis.fuelcast.service.entity.PlatformSettingsEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface PlatformSettingsRepository extends JpaRepository<PlatformSettingsEntity, UUID> {
    Optional<PlatformSettingsEntity> findFirstByTenantIdAndIsDeletedFalse(String tenantId);
}

