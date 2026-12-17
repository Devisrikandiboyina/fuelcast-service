package org.enggis.fuelcast.service.repository;

import org.enggis.fuelcast.service.entity.DailySalesSummaryEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DailySalesSummaryRepository extends JpaRepository<DailySalesSummaryEntity, UUID> {
    Optional<DailySalesSummaryEntity> findByStationIdAndBusinessDateAndTenantIdAndIsDeletedFalse(
            UUID stationId, LocalDate businessDate, String tenantId);

    List<DailySalesSummaryEntity> findAllByStationIdAndBusinessDateBetweenAndTenantIdAndIsDeletedFalseOrderByBusinessDateDesc(
            UUID stationId, LocalDate startDate, LocalDate endDate, String tenantId);
}

