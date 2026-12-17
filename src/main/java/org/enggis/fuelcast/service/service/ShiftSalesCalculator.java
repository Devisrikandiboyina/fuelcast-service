package org.enggis.fuelcast.service.service;

import org.enggis.fuelcast.service.entity.FuelTestingRecordEntity;
import org.enggis.fuelcast.service.entity.MeterReadingEntity;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/** Fuel and money arithmetic for one nozzle in one shift. */
public final class ShiftSalesCalculator {

    private ShiftSalesCalculator() {
    }

    /** Null values mean the figure is not known yet: no closing reading, or no fuel price. */
    public record NozzleSale(BigDecimal dispensed, BigDecimal testing, BigDecimal billable, BigDecimal amount) {
    }

    public static NozzleSale nozzleSale(MeterReadingEntity reading, List<FuelTestingRecordEntity> tests, BigDecimal price) {
        BigDecimal testing = tests.stream().map(FuelTestingRecordEntity::getReturnedToTankLiters)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        if (reading == null || reading.getClosingTotalizerLiters() == null) {
            return new NozzleSale(null, testing, null, null);
        }
        BigDecimal dispensed = reading.getClosingTotalizerLiters().subtract(reading.getOpeningTotalizerLiters());
        BigDecimal billable = dispensed.subtract(testing).max(BigDecimal.ZERO);
        return new NozzleSale(dispensed, testing, billable,
                price != null ? billable.multiply(price).setScale(2, RoundingMode.HALF_UP) : null);
    }

    /** Null as soon as one part is unknown, so a partial amount is never shown as the total. */
    public static BigDecimal sumOrNull(List<BigDecimal> parts) {
        return parts.contains(null) || parts.isEmpty() ? null : parts.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
