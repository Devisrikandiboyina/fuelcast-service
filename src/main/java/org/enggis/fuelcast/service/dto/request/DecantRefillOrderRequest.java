package org.enggis.fuelcast.service.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class DecantRefillOrderRequest {

    @NotNull(message = "Delivered quantity is required")
    @Positive(message = "Delivered quantity must be positive")
    private BigDecimal deliveredQuantityLiters;

    private String challanNumber;
    private String challanUrl;
    private String notes;
}

