package org.enggis.fuelcast.service.repository;

import org.enggis.fuelcast.service.entity.ShiftPaymentCollectionEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface ShiftPaymentCollectionRepository extends JpaRepository<ShiftPaymentCollectionEntity, UUID> {

    List<ShiftPaymentCollectionEntity> findAllByShiftAssignmentIdInAndIsDeletedFalse(Collection<UUID> assignmentIds);

    List<ShiftPaymentCollectionEntity> findAllByStationIdAndBusinessDateAndIsDeletedFalse(UUID stationId, LocalDate businessDate);

    List<ShiftPaymentCollectionEntity> findAllByStationIdAndExpectedSalesAmountIsNullAndIsDeletedFalse(UUID stationId);
}
