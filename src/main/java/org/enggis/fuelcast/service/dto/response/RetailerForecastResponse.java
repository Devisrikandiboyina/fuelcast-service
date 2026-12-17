package org.enggis.fuelcast.service.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.enggis.fuelcast.service.enums.DemandScenario;
import org.enggis.fuelcast.service.enums.FuelType;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RetailerForecastResponse {
    private UUID stationId;
    private String stationName;
    private DemandScenario scenario;
    private double scenarioMultiplier;
    private String modelNote;

    private double predictedZeroFuelHours;
    private String criticalTankName;
    private BigDecimal peakHourOutflowLiters;
    private BigDecimal tankerInflowRequiredLiters;

    private List<TrajectoryPoint> depletionTrajectory;
    private List<HourlyBurnPoint> hourlyBurnProfile;
    private List<TankForecastItem> tankForecasts;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TrajectoryPoint {
        private LocalDate date;
        private BigDecimal dieselLiters;
        private BigDecimal petrolLiters;
        private BigDecimal powerPetrolLiters;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class HourlyBurnPoint {
        private String hourLabel;
        private BigDecimal litersPerHour;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TankForecastItem {
        private UUID tankId;
        private String tankName;
        private FuelType fuelType;
        private BigDecimal currentVolumeLiters;
        private BigDecimal adjustedDailyBurnLiters;
        private double estimatedDaysLeft;
        private BigDecimal recommendedRefillLiters;
    }
}

