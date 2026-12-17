package org.enggis.fuelcast.service.entity;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;
import org.enggis.fuelcast.service.enums.FuelType;
import org.enggis.fuelcast.service.enums.TankRiskStatus;
import org.hibernate.annotations.UuidGenerator;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.UUID;

@EqualsAndHashCode(callSuper = true)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
@Entity
@Table(name = "fuel_tanks", indexes = {
        @Index(name = "idx_fuel_tanks_station", columnList = "station_id")
})
public class FuelTankEntity extends BaseEntity {

    @Id
    @GeneratedValue
    @UuidGenerator
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "station_id", nullable = false)
    private StationEntity station;

    @Column(name = "tank_name", nullable = false, length = 120)
    private String tankName;

    @Enumerated(EnumType.STRING)
    @Column(name = "fuel_type", nullable = false, length = 30)
    private FuelType fuelType;

    @Column(name = "current_volume_liters", nullable = false, precision = 12, scale = 2)
    private BigDecimal currentVolumeLiters;

    @Column(name = "capacity_liters", nullable = false, precision = 12, scale = 2)
    private BigDecimal capacityLiters;

    @Column(name = "min_safe_buffer_liters", nullable = false, precision = 12, scale = 2)
    private BigDecimal minSafeBufferLiters;

    @Column(name = "avg_daily_sales_liters", nullable = false, precision = 12, scale = 2)
    private BigDecimal avgDailySalesLiters;

    @Column(name = "probe_code", length = 60)
    private String probeCode;

    @Column(name = "configured_nozzle_count", nullable = false)
    @Builder.Default
    private int configuredNozzleCount = 0;

    @Column(name = "last_dip_sync_at")
    private Instant lastDipSyncAt;

    /** When the stock was last replaced by a measurement, as opposed to changed by a sale, delivery or loss. */
    @Column(name = "stock_measured_at")
    private Instant stockMeasuredAt;

    @Column(name = "is_active", nullable = false)
    @Builder.Default
    private boolean isActive = true;

    public BigDecimal computeFreeUllageLiters() {
        if (capacityLiters == null || currentVolumeLiters == null) {
            return BigDecimal.ZERO;
        }
        return capacityLiters.subtract(currentVolumeLiters).max(BigDecimal.ZERO);
    }

    public double computeHoursUntilSafeBreach() {
        if (avgDailySalesLiters == null || avgDailySalesLiters.compareTo(BigDecimal.ZERO) <= 0
                || currentVolumeLiters == null || minSafeBufferLiters == null) {
            return 999.0;
        }
        BigDecimal usable = currentVolumeLiters.subtract(minSafeBufferLiters).max(BigDecimal.ZERO);
        BigDecimal hourlyBurn = avgDailySalesLiters.divide(BigDecimal.valueOf(24), 4, RoundingMode.HALF_UP);
        if (hourlyBurn.compareTo(BigDecimal.ZERO) <= 0) {
            return 999.0;
        }
        return usable.divide(hourlyBurn, 1, RoundingMode.HALF_UP).doubleValue();
    }

    public double computeFillPercentage() {
        if (capacityLiters == null || capacityLiters.compareTo(BigDecimal.ZERO) <= 0 || currentVolumeLiters == null) {
            return 0.0;
        }
        return currentVolumeLiters.multiply(BigDecimal.valueOf(100))
                .divide(capacityLiters, 1, RoundingMode.HALF_UP)
                .doubleValue();
    }

    public double computeDaysLeft() {
        if (avgDailySalesLiters == null || avgDailySalesLiters.compareTo(BigDecimal.ZERO) <= 0 || currentVolumeLiters == null) {
            return 99.0;
        }
        return currentVolumeLiters.divide(avgDailySalesLiters, 1, RoundingMode.HALF_UP).doubleValue();
    }

    public TankRiskStatus computeRiskStatus() {
        double daysLeft = computeDaysLeft();
        boolean belowBuffer = minSafeBufferLiters != null && currentVolumeLiters != null
                && currentVolumeLiters.compareTo(minSafeBufferLiters) <= 0;
        if (daysLeft < 3.0 || belowBuffer) {
            return TankRiskStatus.AT_RISK;
        }
        if (daysLeft <= 5.0) {
            return TankRiskStatus.ORDER_SOON;
        }
        return TankRiskStatus.SAFE;
    }
}

