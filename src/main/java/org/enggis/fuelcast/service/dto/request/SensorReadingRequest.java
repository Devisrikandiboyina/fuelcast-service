package org.enggis.fuelcast.service.dto.request;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class SensorReadingRequest {

    @NotNull(message = "Measured volume is required")
    private BigDecimal measuredVolumeLiters;

    private Double temperatureCelsius = 28.5;
    private Double waterLevelMm = 0.0;
    private String sensorSource = "ATG_SENSOR";
}

