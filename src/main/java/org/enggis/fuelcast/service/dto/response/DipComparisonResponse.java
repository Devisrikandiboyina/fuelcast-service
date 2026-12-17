package org.enggis.fuelcast.service.dto.response;

import org.enggis.fuelcast.service.enums.FuelType;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** Variance is the manual dip minus the latest sensor reading; null when either side is missing. */
public record DipComparisonResponse(
        UUID tankId,
        String tankName,
        FuelType fuelType,
        BigDecimal bookStockLiters,
        BigDecimal manualDipMm,
        BigDecimal manualLiters,
        String manualRecordedBy,
        Instant manualRecordedAt,
        BigDecimal sensorLiters,
        Instant sensorRecordedAt,
        BigDecimal varianceLiters,
        BigDecimal toleranceLiters,
        boolean exceedsTolerance) {
}
