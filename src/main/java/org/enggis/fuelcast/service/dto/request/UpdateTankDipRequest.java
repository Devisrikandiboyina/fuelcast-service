package org.enggis.fuelcast.service.dto.request;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class UpdateTankDipRequest {

    @NotNull(message = "Current volume is required")
    private BigDecimal currentVolumeLiters;

    private BigDecimal avgDailySalesLiters;
}

