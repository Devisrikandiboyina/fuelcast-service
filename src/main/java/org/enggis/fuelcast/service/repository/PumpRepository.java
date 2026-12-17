package org.enggis.fuelcast.service.repository;

import org.enggis.fuelcast.service.entity.PumpEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PumpRepository extends JpaRepository<PumpEntity, UUID> {

    List<PumpEntity> findAllByStationIdAndIsDeletedFalseOrderByPumpName(UUID stationId);

    Optional<PumpEntity> findByStationIdAndPumpNameIgnoreCaseAndIsDeletedFalse(UUID stationId, String pumpName);

    Optional<PumpEntity> findByIdAndStationIdAndIsDeletedFalse(UUID id, UUID stationId);
}
