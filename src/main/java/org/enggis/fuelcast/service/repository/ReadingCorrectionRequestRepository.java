package org.enggis.fuelcast.service.repository;

import java.util.Collection;
import org.springframework.data.jpa.repository.EntityGraph;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.Query;
import org.enggis.fuelcast.service.entity.ReadingCorrectionRequestEntity;
import org.enggis.fuelcast.service.enums.CorrectionStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ReadingCorrectionRequestRepository extends JpaRepository<ReadingCorrectionRequestEntity, UUID> {
    List<ReadingCorrectionRequestEntity> findAllByStationIdAndTenantIdAndIsDeletedFalseOrderByCreatedAtDesc(UUID stationId, String tenantId);
    List<ReadingCorrectionRequestEntity> findAllByStationIdAndStatusAndTenantIdAndIsDeletedFalseOrderByCreatedAtDesc(
            UUID stationId, CorrectionStatus status, String tenantId);
    Optional<ReadingCorrectionRequestEntity> findByIdAndTenantIdAndIsDeletedFalse(UUID id, String tenantId);
    Optional<ReadingCorrectionRequestEntity> findTopByMeterReadingIdAndStatusAndTenantIdAndIsDeletedFalseOrderByReviewedAtDesc(
            UUID meterReadingId, CorrectionStatus status, String tenantId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM ReadingCorrectionRequestEntity c WHERE c.id = :id AND c.tenantId = :tenantId AND c.isDeleted = false")
    Optional<ReadingCorrectionRequestEntity> findByIdForUpdate(@Param("id") UUID id, @Param("tenantId") String tenantId);

    List<ReadingCorrectionRequestEntity> findAllByMeterReadingIdInAndIsDeletedFalseOrderByCreatedAtDesc(
            Collection<UUID> readingIds);

    List<ReadingCorrectionRequestEntity> findAllByRequesterUserIdAndTenantIdAndIsDeletedFalseOrderByCreatedAtDesc(
            UUID requesterUserId, String tenantId);

    List<ReadingCorrectionRequestEntity> findAllByStationIdInAndIsDeletedFalseOrderByCreatedAtDesc(Collection<UUID> stationIds);
}
