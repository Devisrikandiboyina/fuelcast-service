package org.enggis.fuelcast.service.repository;

import org.enggis.fuelcast.service.entity.MeterReadingRevisionEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface MeterReadingRevisionRepository extends JpaRepository<MeterReadingRevisionEntity, UUID> {

    List<MeterReadingRevisionEntity> findAllByMeterReadingIdOrderByRevisionNumber(UUID meterReadingId);
}
