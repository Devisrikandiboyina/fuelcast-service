package org.enggis.fuelcast.service.dto.response;

import org.enggis.fuelcast.service.enums.FuelType;

import java.math.BigDecimal;
import java.util.List;

/** {@code expectedAmount} is null while a fuel price is missing or a closing reading is still open. */
public record DutyTotalsResponse(
        BigDecimal dispensedLiters,
        BigDecimal testingLiters,
        BigDecimal billableLiters,
        BigDecimal expectedAmount,
        List<FuelType> missingPrices) {
}
