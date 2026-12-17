package org.enggis.fuelcast.service.repository;

import jakarta.persistence.LockModeType;
import org.enggis.fuelcast.service.entity.OcrExtractionEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface OcrExtractionRepository extends JpaRepository<OcrExtractionEntity, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT e FROM OcrExtractionEntity e WHERE e.id = :id AND e.tenantId = :tenantId")
    Optional<OcrExtractionEntity> findByIdForUpdate(@Param("id") UUID id, @Param("tenantId") String tenantId);

    List<OcrExtractionEntity> findAllByImageSha256AndTenantIdAndUsedAtIsNotNull(String imageSha256, String tenantId);
}
