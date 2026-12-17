package org.enggis.fuelcast.service.service;

import org.enggis.fuelcast.service.enums.EvaporationStatus;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;

/**
 * Stock arithmetic for one tank and one date. Evaporation is only ever what somebody reported and an approver
 * verified; any other missing fuel stays unexplained.
 */
public final class TankReconciliationCalculator {

    private TankReconciliationCalculator() {
    }

    /** Movements of the day. {@code yesterdayClosing} is null when the tank was not measured on the day before. */
    public record Movements(BigDecimal yesterdayClosing, BigDecimal deliveries, BigDecimal meteredSales,
                            BigDecimal testingReturned) {

        public BigDecimal expectedStock() {
            return yesterdayClosing == null ? null
                    : yesterdayClosing.add(deliveries).subtract(meteredSales).add(testingReturned);
        }
    }

    public record Result(BigDecimal expectedStock, BigDecimal variance, BigDecimal pending, BigDecimal unexplained,
                         EvaporationStatus status) {
    }

    /**
     * How much of a nozzle's sales still has to come off a tank that was measured at {@code measuredAt}. Fuel sold before
     * the measurement is already missing from it. When the tank was dipped in the middle of the shift nobody knows the
     * exact split, so the sales are shared out by time.
     */
    public static BigDecimal soldAfterMeasurement(BigDecimal sold, Instant opened, Instant closed, Instant measuredAt) {
        if (measuredAt == null || !measuredAt.isAfter(opened)) {
            return sold;
        }
        long shift = Duration.between(opened, closed).toMillis();
        long after = Duration.between(measuredAt, closed).toMillis();
        if (after <= 0 || shift <= 0) {
            return BigDecimal.ZERO;
        }
        return sold.multiply(BigDecimal.valueOf(after)).divide(BigDecimal.valueOf(shift), 2, RoundingMode.HALF_UP);
    }

    public static Result reconcile(Movements movements, BigDecimal physicalDip, BigDecimal reported, BigDecimal verified) {
        BigDecimal expected = movements.expectedStock();
        BigDecimal variance = expected == null ? null : expected.subtract(physicalDip);
        BigDecimal pending = reported.subtract(verified).max(BigDecimal.ZERO);
        BigDecimal unexplained = variance == null ? null : variance.subtract(verified).max(BigDecimal.ZERO);
        EvaporationStatus status = pending.signum() > 0 ? EvaporationStatus.PENDING_VERIFICATION
                : unexplained != null && unexplained.signum() == 0 ? EvaporationStatus.VERIFIED
                : EvaporationStatus.ATTENTION_REQUIRED;
        return new Result(expected, variance, pending, unexplained, status);
    }
}
