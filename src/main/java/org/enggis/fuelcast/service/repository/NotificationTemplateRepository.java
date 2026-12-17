package org.enggis.fuelcast.service.repository;

import org.enggis.fuelcast.service.entity.NotificationTemplateEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface NotificationTemplateRepository extends JpaRepository<NotificationTemplateEntity, UUID> {
    List<NotificationTemplateEntity> findAllByTenantIdAndIsDeletedFalse(String tenantId);
    Optional<NotificationTemplateEntity> findByTemplateTypeAndLanguageAndTenantIdAndIsDeletedFalse(
            String templateType, String language, String tenantId);
}

