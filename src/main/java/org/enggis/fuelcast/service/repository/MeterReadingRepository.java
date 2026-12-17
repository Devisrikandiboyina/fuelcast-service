package org.enggis.fuelcast.service.repository;

import java.util.Collection;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.Query;
import org.enggis.fuelcast.service.entity.MeterReadingEntity;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface MeterReadingRepository extends JpaRepository<MeterReadingEntity, UUID> {
    Optional<MeterReadingEntity> findByIdAndTenantIdAndIsDeletedFalse(UUID id, String tenantId);
    Optional<MeterReadingEntity> findByShiftAssignmentIdAndDispensingPointIdAndTenantIdAndIsDeletedFalse(
            UUID shiftAssignmentId, UUID dispensingPointId, String tenantId);
    Optional<MeterReadingEntity> findTopByDispensingPointIdAndClosingTotalizerLitersIsNotNullAndTenantIdAndIsDeletedFalseOrderByClosingCapturedAtDesc(
            UUID dispensingPointId, String tenantId);
    List<MeterReadingEntity> findAllByStationIdAndTenantIdAndIsDeletedFalseOrderByCreatedAtDesc(UUID stationId, String tenantId);
    List<MeterReadingEntity> findAllBySubmittedByUserIdAndTenantIdAndIsDeletedFalseOrderByCreatedAtDesc(UUID userId, String tenantId);

    @EntityGraph(attributePaths = {"dispensingPoint", "shiftAssignment", "shiftAssignment.shiftConfig", "tank"})
    List<MeterReadingEntity> findAllByStationIdAndBusinessDateAndTenantIdAndIsDeletedFalse(
            UUID stationId, LocalDate businessDate, String tenantId);

    List<MeterReadingEntity> findAllByShiftAssignmentIdAndTenantIdAndIsDeletedFalse(UUID shiftAssignmentId, String tenantId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM MeterReadingEntity r WHERE r.id = :id AND r.tenantId = :tenantId AND r.isDeleted = false")
    Optional<MeterReadingEntity> findByIdForUpdate(@Param("id") UUID id, @Param("tenantId") String tenantId);

    List<MeterReadingEntity> findAllByShiftAssignmentIdInAndIsDeletedFalse(Collection<UUID> assignmentIds);
}
