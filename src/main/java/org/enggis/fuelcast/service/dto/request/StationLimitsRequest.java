package org.enggis.fuelcast.service.dto.request;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class StationLimitsRequest {

    @NotNull(message = "Authorized testing quantity is required")
    @PositiveOrZero
    @Digits(integer = 6, fraction = 2)
    private BigDecimal authorizedTestingLiters;

    @NotNull(message = "Dip variance tolerance is required")
    @PositiveOrZero
    @Digits(integer = 8, fraction = 2)
    private BigDecimal dipVarianceToleranceLiters;

    /** Left as it is when empty. */
    private Boolean sensorEnabled;
}
