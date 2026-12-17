package org.enggis.fuelcast.service.dto.request;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.Data;

import java.math.BigDecimal;
import java.util.UUID;

@Data
public class ManualDipRequest {

    @NotNull(message = "Tank ID is required")
    private UUID tankId;

    @NotNull(message = "Enter the dip measurement in mm")
    @Positive
    @Digits(integer = 6, fraction = 1)
    private BigDecimal rawDipMm;

    @NotNull(message = "Enter the calibrated volume in litres")
    @PositiveOrZero
    @Digits(integer = 10, fraction = 2)
    private BigDecimal measuredVolumeLiters;
}
