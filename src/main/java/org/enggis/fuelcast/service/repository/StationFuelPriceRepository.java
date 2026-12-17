package org.enggis.fuelcast.service.repository;

import org.enggis.fuelcast.service.entity.StationFuelPriceEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface StationFuelPriceRepository extends JpaRepository<StationFuelPriceEntity, UUID> {

    List<StationFuelPriceEntity> findAllByStationIdAndIsDeletedFalseOrderByEffectiveFromDesc(UUID stationId);
}
