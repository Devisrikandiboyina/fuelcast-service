package org.enggis.fuelcast.service.repository;

import java.util.Collection;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.enggis.fuelcast.service.entity.ShiftAssignmentEntity;
import org.enggis.fuelcast.service.enums.ShiftStatus;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ShiftAssignmentRepository extends JpaRepository<ShiftAssignmentEntity, UUID> {
    List<ShiftAssignmentEntity> findAllByStationIdAndTenantIdAndIsDeletedFalseOrderByScheduledStartAtDesc(UUID stationId, String tenantId);
    List<ShiftAssignmentEntity> findAllByStationIdAndShiftDateAndTenantIdAndIsDeletedFalse(UUID stationId, LocalDate shiftDate, String tenantId);
    List<ShiftAssignmentEntity> findAllByStaffProfileIdAndTenantIdAndIsDeletedFalseOrderByScheduledStartAtDesc(UUID staffProfileId, String tenantId);
    Optional<ShiftAssignmentEntity> findByIdAndTenantIdAndIsDeletedFalse(UUID id, String tenantId);

    /** Non-cancelled assignments of a retailer whose scheduled time overlaps the given window. */
    @EntityGraph(attributePaths = {"shiftConfig", "staffProfile", "staffProfile.user", "dispensingPoint"})
    @Query("""
            SELECT a FROM ShiftAssignmentEntity a
            WHERE a.station.retailer.id = :retailerId
              AND a.tenantId = :tenantId
              AND a.isDeleted = false
              AND a.status <> org.enggis.fuelcast.service.enums.ShiftStatus.CANCELLED
              AND a.scheduledStartAt < :endAt
              AND a.scheduledEndAt > :startAt
            """)
    List<ShiftAssignmentEntity> findOverlapping(
            @Param("retailerId") UUID retailerId, @Param("tenantId") String tenantId,
            @Param("startAt") Instant startAt, @Param("endAt") Instant endAt);

    /** Assignments being worked now, plus the ones still scheduled to start before {@code dayEnd}. */
    @EntityGraph(attributePaths = {"shiftConfig", "dispensingPoint"})
    @Query("""
            SELECT a FROM ShiftAssignmentEntity a
            WHERE a.station.retailer.id = :retailerId
              AND a.tenantId = :tenantId
              AND a.isDeleted = false
              AND (a.status IN (org.enggis.fuelcast.service.enums.ShiftStatus.ACTIVE,
                                org.enggis.fuelcast.service.enums.ShiftStatus.HANDOVER_PENDING)
                   OR (a.status = org.enggis.fuelcast.service.enums.ShiftStatus.SCHEDULED
                       AND a.scheduledStartAt < :dayEnd
                       AND a.scheduledEndAt > :now))
            ORDER BY a.scheduledStartAt
            """)
    List<ShiftAssignmentEntity> findCurrent(
            @Param("retailerId") UUID retailerId, @Param("tenantId") String tenantId,
            @Param("now") Instant now, @Param("dayEnd") Instant dayEnd);

    List<ShiftAssignmentEntity> findAllByStaffProfileIdAndStatusAndScheduledEndAtAfterAndTenantIdAndIsDeletedFalse(
            UUID staffProfileId, ShiftStatus status, Instant after, String tenantId);

    List<ShiftAssignmentEntity> findAllByShiftConfigIdAndStatusAndScheduledEndAtAfterAndTenantIdAndIsDeletedFalse(
            UUID shiftConfigId, ShiftStatus status, Instant after, String tenantId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT a FROM ShiftAssignmentEntity a WHERE a.id = :id AND a.tenantId = :tenantId AND a.isDeleted = false")
    Optional<ShiftAssignmentEntity> findByIdForUpdate(@Param("id") UUID id, @Param("tenantId") String tenantId);

    /** Every nozzle assignment that makes up one person's duty: same person, shift and business date. */
    @Query("""
            SELECT a FROM ShiftAssignmentEntity a
            WHERE a.staffProfile.id = :staffId AND a.shiftConfig.id = :shiftConfigId AND a.shiftDate = :shiftDate
              AND a.station.id = :stationId AND a.isDeleted = false
              AND a.status <> org.enggis.fuelcast.service.enums.ShiftStatus.CANCELLED
            """)
    List<ShiftAssignmentEntity> findDuty(
            @Param("staffId") UUID staffId, @Param("shiftConfigId") UUID shiftConfigId,
            @Param("shiftDate") LocalDate shiftDate, @Param("stationId") UUID stationId);

    @EntityGraph(attributePaths = {"shiftConfig", "dispensingPoint", "dispensingPoint.pump", "staffProfile", "staffProfile.user", "station"})
    List<ShiftAssignmentEntity> findAllByStaffProfileIdAndShiftDateBetweenAndIsDeletedFalse(
            UUID staffProfileId, LocalDate from, LocalDate to);

    /** Assignments on a nozzle that start after {@code after}, earliest first. */
    @Query("""
            SELECT a FROM ShiftAssignmentEntity a
            WHERE a.dispensingPoint.id = :pointId AND a.isDeleted = false
              AND a.status IN (org.enggis.fuelcast.service.enums.ShiftStatus.SCHEDULED,
                               org.enggis.fuelcast.service.enums.ShiftStatus.ACTIVE)
              AND a.scheduledStartAt > :after AND a.scheduledStartAt <= :until
            ORDER BY a.scheduledStartAt
            """)
    List<ShiftAssignmentEntity> findUpcomingOnNozzle(
            @Param("pointId") UUID pointId, @Param("after") Instant after, @Param("until") Instant until);

    /** Closed shifts on a nozzle that are still waiting for somebody to take over, latest first. */
    @Query("""
            SELECT a FROM ShiftAssignmentEntity a
            WHERE a.dispensingPoint.id = :pointId AND a.isDeleted = false
              AND a.status = org.enggis.fuelcast.service.enums.ShiftStatus.HANDOVER_PENDING
              AND a.scheduledStartAt < :before AND a.scheduledStartAt >= :since
            ORDER BY a.scheduledStartAt DESC
            """)
    List<ShiftAssignmentEntity> findWaitingForHandover(
            @Param("pointId") UUID pointId, @Param("since") Instant since, @Param("before") Instant before);
}
