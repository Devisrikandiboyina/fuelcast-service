package org.enggis.fuelcast.service.dto.request;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;
import java.util.UUID;

@Data
public class FuelTestingRequest {

    @NotNull(message = "Shift assignment ID is required")
    private UUID shiftAssignmentId;

    /** A meter photo is optional for testing. When one is given, its value is used and a typed value is ignored. */
    private UUID beforeExtractionId;

    private UUID afterExtractionId;

    @PositiveOrZero
    @Digits(integer = 12, fraction = 2)
    private BigDecimal beforeReadingLiters;

    @PositiveOrZero
    @Digits(integer = 12, fraction = 2)
    private BigDecimal afterReadingLiters;

    @NotNull(message = "Enter the fuel returned to the tank")
    @PositiveOrZero
    @Digits(integer = 8, fraction = 2)
    private BigDecimal returnedToTankLiters;

    /** Required when the test goes over the station's limit. */
    @Size(max = 300)
    private String staffExplanation;
}
