package org.enggis.fuelcast.service.dto.request;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
public class AcceptRefillOrderRequest {
    private BigDecimal approvedQuantityLiters;
    private LocalDate scheduledDate;
    private String notes;
}

