package org.enggis.fuelcast.service.dto.request;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Data;
import org.enggis.fuelcast.service.enums.FuelType;

import java.math.BigDecimal;
import java.time.Instant;

@Data
public class FuelPriceRequest {

    @NotNull(message = "Fuel type is required")
    private FuelType fuelType;

    @NotNull(message = "Price is required")
    @Positive
    @Digits(integer = 6, fraction = 2)
    private BigDecimal pricePerLiter;

    /** Defaults to now. */
    private Instant effectiveFrom;
}
