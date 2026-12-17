package org.enggis.fuelcast.service.dto.response;

import org.enggis.fuelcast.service.enums.FuelType;

import java.math.BigDecimal;
import java.time.Instant;

public record FuelPriceResponse(
        FuelType fuelType,
        BigDecimal pricePerLiter,
        Instant effectiveFrom) {
}
