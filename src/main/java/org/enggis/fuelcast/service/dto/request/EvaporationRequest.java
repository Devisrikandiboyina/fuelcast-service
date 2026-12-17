package org.enggis.fuelcast.service.dto.request;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
public class EvaporationRequest {

    /** Today when empty. */
    private LocalDate businessDate;

    @NotNull(message = "Enter the physical dip")
    @PositiveOrZero
    @Digits(integer = 10, fraction = 2)
    private BigDecimal physicalDipLiters;

    @PositiveOrZero
    @Digits(integer = 8, fraction = 1)
    private BigDecimal rawDipMm;

    @NotNull(message = "Enter the evaporation, or 0 if there is none")
    @PositiveOrZero
    @Digits(integer = 8, fraction = 2)
    private BigDecimal reportedEvaporationLiters;

    @Size(max = 500)
    private String notes;
}
