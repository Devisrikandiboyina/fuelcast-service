package org.enggis.fuelcast.service.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.enggis.fuelcast.service.enums.FuelType;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DailySalesSummaryResponse {
    private UUID id;
    private UUID stationId;
    private String stationName;
    private LocalDate businessDate;
    private BigDecimal totalSalesLiters;
    private int totalShiftsConfigured;
    private int completedShiftsCount;
    private String status;
    private boolean finalizationBlocked;
    private long unresolvedDiscrepancyCount;
    private String finalizationBlockReason;
    private Collections collections;
    private List<NozzleSalesItem> nozzleWiseSales;
    private List<ShiftSalesItem> shiftWiseSales;
    private List<FuelTypeSalesItem> fuelTypeWiseSales;
    private Instant calculatedAt;
    private Instant lastRecalculatedAt;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class NozzleSalesItem {
        private UUID dispensingPointId;
        private String pointCode;
        private String pointName;
        private FuelType fuelType;
        private BigDecimal litersSold;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ShiftSalesItem {
        private UUID shiftConfigId;
        private String shiftName;
        private BigDecimal litersSold;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class FuelTypeSalesItem {
        private FuelType fuelType;
        private BigDecimal litersSold;
    }

    /** Money and testing totals of the day. {@code priceMissing} means some sales could not be valued yet. */
    public record Collections(BigDecimal cashAmount, BigDecimal upiAmount, BigDecimal cardAmount, BigDecimal totalCollected,
            BigDecimal expectedSalesAmount, BigDecimal paymentDifference, boolean priceMissing, BigDecimal testingLiters,
            long handoverPendingCount) {
    }
}
