package org.enggis.fuelcast.service.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TankSensorReadingResponse {
    private UUID id;
    private UUID stationId;
    private UUID tankId;
    private String tankName;
    private String probeCode;
    private BigDecimal measuredVolumeLiters;
    private BigDecimal ullageLiters;
    private Double temperatureCelsius;
    private Double waterLevelMm;
    private String sensorSource;
    private Instant recordedAt;
}

