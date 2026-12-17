package org.enggis.fuelcast.service.entity;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;
import org.enggis.fuelcast.service.enums.EvaporationStatus;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UuidGenerator;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/** One tank's stock reconciliation for one business date. */
@EqualsAndHashCode(callSuper = true)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
@Entity
@Table(name = "tank_evaporation_records",
        uniqueConstraints = @UniqueConstraint(name = "uk_evaporation_tank_date", columnNames = {"tank_id", "business_date"}),
        indexes = @Index(name = "idx_evaporation_station_date", columnList = "station_id, business_date"))
public class TankEvaporationRecordEntity extends BaseEntity {

    @Id
    @GeneratedValue
    @UuidGenerator
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "station_id", nullable = false)
    private StationEntity station;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "tank_id", nullable = false)
    private FuelTankEntity tank;

    @Column(name = "business_date", nullable = false)
    private LocalDate businessDate;

    /** Null when nobody measured the tank on the day before, and so are the figures that depend on it. */
    @Column(name = "yesterday_closing_liters", precision = 12, scale = 2)
    private BigDecimal yesterdayClosingLiters;

    @Column(name = "deliveries_received_liters", nullable = false, precision = 12, scale = 2)
    private BigDecimal deliveriesReceivedLiters;

    @Column(name = "metered_sales_liters", nullable = false, precision = 12, scale = 2)
    private BigDecimal meteredSalesLiters;

    @Column(name = "testing_returned_liters", nullable = false, precision = 12, scale = 2)
    private BigDecimal testingReturnedLiters;

    @Column(name = "expected_book_stock_liters", precision = 12, scale = 2)
    private BigDecimal expectedBookStockLiters;

    @Column(name = "physical_dip_liters", nullable = false, precision = 12, scale = 2)
    private BigDecimal physicalDipLiters;

    @Column(name = "dip_taken_at")
    private Instant dipTakenAt;

    @Column(name = "physical_variance_liters", precision = 12, scale = 2)
    private BigDecimal physicalVarianceLiters;

    @Column(name = "reported_evaporation_liters", nullable = false, precision = 10, scale = 2)
    private BigDecimal reportedEvaporationLiters;

    @Column(name = "verified_evaporation_liters", nullable = false, precision = 10, scale = 2)
    private BigDecimal verifiedEvaporationLiters;

    /** The part of the verified evaporation already taken off the tank's stock. */
    @Column(name = "stock_deducted_liters", precision = 10, scale = 2)
    private BigDecimal stockDeductedLiters;

    @Column(name = "pending_verification_liters", nullable = false, precision = 10, scale = 2)
    private BigDecimal pendingVerificationLiters;

    @Column(name = "unexplained_loss_liters", precision = 12, scale = 2)
    private BigDecimal unexplainedLossLiters;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "status", nullable = false, length = 40)
    private EvaporationStatus status;

    @Column(name = "reported_by_user_id", nullable = false)
    private UUID reportedByUserId;

    @Column(name = "reported_by_name", length = 200)
    private String reportedByName;

    @Column(name = "notes", length = 500)
    private String notes;

    @Column(name = "verified_by_user_id")
    private UUID verifiedByUserId;

    @Column(name = "verified_at")
    private Instant verifiedAt;

    @Column(name = "review_notes", length = 500)
    private String reviewNotes;
}
