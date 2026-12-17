package org.enggis.fuelcast.service.dto.request;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class PaymentCollectionRequest {

    @NotNull(message = "Enter the cash amount")
    @PositiveOrZero
    @Digits(integer = 10, fraction = 2)
    private BigDecimal cashAmount;

    @NotNull(message = "Enter the UPI amount")
    @PositiveOrZero
    @Digits(integer = 10, fraction = 2)
    private BigDecimal upiAmount;

    @NotNull(message = "Enter the card amount")
    @PositiveOrZero
    @Digits(integer = 10, fraction = 2)
    private BigDecimal cardAmount;

    @Size(max = 500)
    private String remarks;
}
