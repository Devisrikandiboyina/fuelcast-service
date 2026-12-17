package org.enggis.fuelcast.service.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.enggis.fuelcast.service.enums.FuelType;
import org.enggis.fuelcast.service.enums.TankRiskStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DistributorDashboardResponse {

    private String distributorName;
    private long totalMonitoredStations;
    private long activeTelemetryStations;
    private long pumpsAtRiskCount;
    private long refillsThisWeekCount;
    private BigDecimal refillsThisWeekLiters;
    private long refillsThisWeekTankers;
    private double avgTankDaysLeft;

    private BigDecimal totalNetworkCapacityLiters;
    private BigDecimal totalBufferThresholdLiters;

    private RiskStatusBreakdown riskBreakdown;
    private List<ForecastSeriesPoint> forecastSeries;
    private List<UrgentPumpItem> urgentPumps;
    private List<OperationalAlertResponse> recentAlerts;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RiskStatusBreakdown {
        private long safeCount;
        private double safePercent;
        private long orderSoonCount;
        private double orderSoonPercent;
        private long atRiskCount;
        private double atRiskPercent;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ForecastSeriesPoint {
        private LocalDate date;
        private BigDecimal petrolLiters;
        private BigDecimal powerPetrolLiters;
        private BigDecimal dieselLiters;
        private BigDecimal scheduledInflowLiters;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class UrgentPumpItem {
        private UUID stationId;
        private String stationName;
        private String location;
        private UUID tankId;
        private String tankName;
        private FuelType fuelType;
        private BigDecimal currentVolumeLiters;
        private BigDecimal capacityLiters;
        private double daysLeft;
        private int deliveryLeadDays;
        private TankRiskStatus riskStatus;
    }
}

