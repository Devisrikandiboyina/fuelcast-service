package org.enggis.fuelcast.service.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Data;
import org.enggis.fuelcast.service.enums.FuelType;

import java.math.BigDecimal;

@Data
public class CreateTankRequest {

    @NotBlank(message = "Tank name is required")
    private String tankName;

    @NotNull(message = "Fuel type is required")
    private FuelType fuelType;

    @NotNull(message = "Current volume is required")
    private BigDecimal currentVolumeLiters;

    @NotNull(message = "Capacity is required")
    @Positive(message = "Capacity must be positive")
    private BigDecimal capacityLiters;

    @NotNull(message = "Min safe buffer is required")
    private BigDecimal minSafeBufferLiters;

    @NotNull(message = "Average daily sales is required")
    private BigDecimal avgDailySalesLiters;

    private String probeCode;

    /**
     * Optional number of dispensing points/nozzles to auto-configure on this ground tank.
     */
    private Integer nozzleCount;

    private String nozzlePrefix;
}

