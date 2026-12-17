package org.enggis.fuelcast.service.entity;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.UuidGenerator;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@EqualsAndHashCode(callSuper = true)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
@Entity
@Table(name = "daily_sales_summaries", indexes = {
        @Index(name = "idx_daily_sales_station_date", columnList = "station_id, business_date")
}, uniqueConstraints = {
        @UniqueConstraint(name = "uk_daily_sales_station_date_tenant", columnNames = {"station_id", "business_date", "tenant_id"})
})
public class DailySalesSummaryEntity extends BaseEntity {

    @Id
    @GeneratedValue
    @UuidGenerator
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "station_id", nullable = false)
    private StationEntity station;

    @Column(name = "business_date", nullable = false)
    private LocalDate businessDate;

    @Column(name = "total_sales_liters", nullable = false, precision = 14, scale = 2)
    @Builder.Default
    private BigDecimal totalSalesLiters = BigDecimal.ZERO;

    @Column(name = "total_shifts_configured", nullable = false)
    private int totalShiftsConfigured;

    @Column(name = "completed_shifts_count", nullable = false)
    private int completedShiftsCount;

    @Column(name = "status", nullable = false, length = 30)
    @Builder.Default
    private String status = "PROVISIONAL";

    @Column(name = "nozzle_wise_json", columnDefinition = "LONGTEXT")
    private String nozzleWiseJson;

    @Column(name = "shift_wise_json", columnDefinition = "LONGTEXT")
    private String shiftWiseJson;

    @Column(name = "fuel_type_wise_json", columnDefinition = "LONGTEXT")
    private String fuelTypeWiseJson;

    @Column(name = "calculated_at", nullable = false)
    private Instant calculatedAt;

    @Column(name = "last_recalculated_at")
    private Instant lastRecalculatedAt;
}

