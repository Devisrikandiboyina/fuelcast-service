package org.enggis.fuelcast.service.dto.request;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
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

    @NotNull(message = "Capture the before-testing photo")
    private UUID beforeExtractionId;

    @NotNull(message = "Capture the after-testing photo")
    private UUID afterExtractionId;

    @NotNull(message = "Enter the fuel returned to the tank")
    @PositiveOrZero
    @Digits(integer = 8, fraction = 2)
    private BigDecimal returnedToTankLiters;

    @NotBlank(message = "Testing reason is required")
    @Size(max = 300)
    private String reason;
}
