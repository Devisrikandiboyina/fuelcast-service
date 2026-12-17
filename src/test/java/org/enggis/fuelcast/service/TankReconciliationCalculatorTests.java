package org.enggis.fuelcast.service;

import org.enggis.fuelcast.service.enums.EvaporationStatus;
import org.enggis.fuelcast.service.service.TankReconciliationCalculator;
import org.enggis.fuelcast.service.service.TankReconciliationCalculator.Movements;
import org.enggis.fuelcast.service.service.TankReconciliationCalculator.Result;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class TankReconciliationCalculatorTests {

    @Test
    void missingFuelBeyondVerifiedEvaporationStaysUnexplained() {
        // 10,000 + 5,000 - 3,000 + 5 = 12,005 expected; 11,980 measured
        Result result = reconcile("10000", "11980", "10", "6");
        assertThat(result.expectedStock()).isEqualByComparingTo("12005");
        assertThat(result.variance()).isEqualByComparingTo("25");
        assertThat(result.pending()).isEqualByComparingTo("4");
        assertThat(result.unexplained()).isEqualByComparingTo("19");
        assertThat(result.status()).isEqualTo(EvaporationStatus.PENDING_VERIFICATION);
    }

    @Test
    void fullyVerifiedLossIsVerifiedAndAnyRemainderNeedsAttention() {
        assertThat(reconcile("10000", "11995", "10", "10").status()).isEqualTo(EvaporationStatus.VERIFIED);
        assertThat(reconcile("10000", "11980", "10", "10").status()).isEqualTo(EvaporationStatus.ATTENTION_REQUIRED);
    }

    @Test
    void moreFuelThanExpectedIsNotALoss() {
        Result result = reconcile("10000", "12100", "0", "0");
        assertThat(result.variance()).isEqualByComparingTo("-95");
        assertThat(result.unexplained()).isEqualByComparingTo("0");
    }

    @Test
    void withoutYesterdaysStockTheLossIsUnknownNotZero() {
        Result result = reconcile(null, "11980", "0", "0");
        assertThat(result.expectedStock()).isNull();
        assertThat(result.unexplained()).isNull();
        assertThat(result.status()).isEqualTo(EvaporationStatus.ATTENTION_REQUIRED);
    }

    @Test
    void onlySalesAfterTheLastMeasurementStillComeOffTheTank() {
        Instant open = Instant.parse("2026-12-17T00:00:00Z");
        Instant close = open.plusSeconds(8 * 3600);
        assertThat(sold(open, close, null)).isEqualByComparingTo("800");
        assertThat(sold(open, close, open)).isEqualByComparingTo("800");
        assertThat(sold(open, close, open.plusSeconds(6 * 3600))).isEqualByComparingTo("200");
        assertThat(sold(open, close, close.plusSeconds(60))).isEqualByComparingTo("0");
    }

    private static BigDecimal sold(Instant open, Instant close, Instant measured) {
        return TankReconciliationCalculator.soldAfterMeasurement(new BigDecimal("800"), open, close, measured);
    }

    private static Result reconcile(String yesterday, String dip, String reported, String verified) {
        Movements movements = new Movements(yesterday == null ? null : new BigDecimal(yesterday),
                new BigDecimal("5000"), new BigDecimal("3000"), new BigDecimal("5"));
        return TankReconciliationCalculator.reconcile(movements, new BigDecimal(dip), new BigDecimal(reported),
                new BigDecimal(verified));
    }
}
