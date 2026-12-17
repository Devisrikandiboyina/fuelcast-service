package org.enggis.fuelcast.service.repository;

import java.util.Collection;
import org.springframework.data.jpa.repository.EntityGraph;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.enggis.fuelcast.service.entity.ShiftHandoverEntity;
import org.enggis.fuelcast.service.enums.HandoverStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ShiftHandoverRepository extends JpaRepository<ShiftHandoverEntity, UUID> {

    Optional<ShiftHandoverEntity> findByIdAndTenantIdAndIsDeletedFalse(UUID id, String tenantId);

    Optional<ShiftHandoverEntity> findByOutgoingShiftIdAndIncomingShiftIdAndDispensingPointIdAndTenantIdAndIsDeletedFalse(
            UUID outgoingShiftId, UUID incomingShiftId, UUID dispensingPointId, String tenantId);

    List<ShiftHandoverEntity> findAllByStationIdAndTenantIdAndIsDeletedFalseOrderByCreatedAtDesc(
            UUID stationId, String tenantId);

    List<ShiftHandoverEntity> findAllByStationIdAndStatusAndTenantIdAndIsDeletedFalseOrderByCreatedAtDesc(
            UUID stationId, HandoverStatus status, String tenantId);

    @Query("""
            select h from ShiftHandoverEntity h
            where h.tenantId = :tenantId
              and h.isDeleted = false
              and (h.outgoingStaff.user.id = :userId or h.incomingStaff.user.id = :userId)
            order by h.createdAt desc
            """)
    List<ShiftHandoverEntity> findAllForStaffUser(
            @Param("userId") UUID userId, @Param("tenantId") String tenantId);

    @Query("""
            select h from ShiftHandoverEntity h
            where h.tenantId = :tenantId
              and h.isDeleted = false
              and (h.outgoingReading.id = :readingId or h.incomingReading.id = :readingId)
            """)
    List<ShiftHandoverEntity> findAllByReadingId(
            @Param("readingId") UUID readingId, @Param("tenantId") String tenantId);

    @Query("""
            select h from ShiftHandoverEntity h
            where h.station.id = :stationId
              and h.tenantId = :tenantId
              and h.isDeleted = false
              and h.status = :status
              and (h.businessDate = :businessDate or h.incomingBusinessDate = :businessDate)
            """)
    List<ShiftHandoverEntity> findAllByStationAndStatusAffectingDate(
            @Param("stationId") UUID stationId,
            @Param("status") HandoverStatus status,
            @Param("businessDate") LocalDate businessDate,
            @Param("tenantId") String tenantId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT h FROM ShiftHandoverEntity h WHERE h.id = :id AND h.tenantId = :tenantId AND h.isDeleted = false")
    Optional<ShiftHandoverEntity> findByIdForUpdate(@Param("id") UUID id, @Param("tenantId") String tenantId);

    List<ShiftHandoverEntity> findAllByOutgoingShiftIdInAndIsDeletedFalse(Collection<UUID> assignmentIds);

    List<ShiftHandoverEntity> findAllByIncomingShiftIdAndIsDeletedFalse(UUID assignmentId);
}
