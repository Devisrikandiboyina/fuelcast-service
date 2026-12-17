package org.enggis.fuelcast.service.repository;

import org.enggis.fuelcast.service.entity.FuelTestingRecordEntity;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface FuelTestingRecordRepository extends JpaRepository<FuelTestingRecordEntity, UUID> {

    Optional<FuelTestingRecordEntity> findByIdAndTenantIdAndIsDeletedFalse(UUID id, String tenantId);

    @EntityGraph(attributePaths = {"dispensingPoint", "shiftAssignment", "shiftAssignment.shiftConfig", "staffProfile", "staffProfile.user"})
    List<FuelTestingRecordEntity> findAllByStaffProfileUserIdAndTenantIdAndBusinessDateAndIsDeletedFalseOrderByTestedAtDesc(
            UUID userId, String tenantId, LocalDate businessDate);

    List<FuelTestingRecordEntity> findAllByShiftAssignmentIdInAndIsDeletedFalseOrderByTestedAt(
            Collection<UUID> assignmentIds);

    @EntityGraph(attributePaths = {"dispensingPoint", "shiftAssignment", "shiftAssignment.shiftConfig", "staffProfile", "staffProfile.user"})
    List<FuelTestingRecordEntity> findAllByStationIdAndBusinessDateBetweenAndIsDeletedFalseOrderByTestedAtDesc(
            UUID stationId, LocalDate from, LocalDate to);
}
