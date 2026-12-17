package org.enggis.fuelcast.service.dto.request;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class VerifyEvaporationRequest {

    @NotNull(message = "Enter the evaporation you accept")
    @PositiveOrZero
    @Digits(integer = 8, fraction = 2)
    private BigDecimal verifiedEvaporationLiters;

    @Size(max = 500)
    private String reviewNotes;
}
