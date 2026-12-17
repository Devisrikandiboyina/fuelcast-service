package org.enggis.fuelcast.service.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.enggis.fuelcast.service.enums.FuelType;
import org.enggis.fuelcast.service.enums.TankRiskStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FuelTankResponse {
    private UUID id;
    private UUID stationId;
    private String stationName;
    private String tankName;
    private FuelType fuelType;
    private BigDecimal currentVolumeLiters;
    private BigDecimal capacityLiters;
    private BigDecimal minSafeBufferLiters;
    private BigDecimal avgDailySalesLiters;
    private BigDecimal freeUllageLiters;
    private String probeCode;
    private int configuredNozzleCount;
    private java.util.List<DispensingPointResponse> dispensingPoints;
    private double fillPercentage;
    private double daysLeft;
    private double hoursUntilSafeBreach;
    private TankRiskStatus riskStatus;
    private Instant lastDipSyncAt;
}

