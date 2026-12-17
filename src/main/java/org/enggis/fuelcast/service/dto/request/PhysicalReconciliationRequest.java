package org.enggis.fuelcast.service.dto.request;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;
import java.util.UUID;

@Data
public class PhysicalReconciliationRequest {

    @NotNull(message = "Tank ID is required")
    private UUID tankId;

    @NotNull(message = "Measured dip volume is required")
    private BigDecimal measuredDipLiters;

    private String notes;
}

