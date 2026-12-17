package org.enggis.fuelcast.service.dto.response;

import org.enggis.fuelcast.service.enums.FuelType;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record TankDipResponse(
        UUID id,
        UUID tankId,
        String tankName,
        FuelType fuelType,
        BigDecimal rawDipMm,
        BigDecimal measuredVolumeLiters,
        String recordedBy,
        Instant recordedAt) {
}
