package org.enggis.fuelcast.service.dto.response;

import org.enggis.fuelcast.service.enums.FuelType;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record StationSettingsResponse(
        UUID stationId,
        List<FuelPriceResponse> fuelPrices,
        List<FuelType> fuelTypes,
        BigDecimal authorizedTestingLiters,
        BigDecimal dipVarianceToleranceLiters,
        boolean sensorEnabled) {
}
