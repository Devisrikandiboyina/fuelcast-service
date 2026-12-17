package org.enggis.fuelcast.service.dto.response;

import org.enggis.fuelcast.service.enums.FuelType;

import java.math.BigDecimal;
import java.util.UUID;

public record DipTankResponse(
        UUID id,
        String tankName,
        FuelType fuelType,
        BigDecimal capacityLiters) {
}
