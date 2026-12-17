package org.enggis.fuelcast.service.entity;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;
import org.enggis.fuelcast.service.enums.TestingReviewStatus;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UuidGenerator;
import org.hibernate.type.SqlTypes;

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
@Table(name = "fuel_testing_records", indexes = {
        @Index(name = "idx_testing_station_date", columnList = "station_id, business_date"),
        @Index(name = "idx_testing_assignment", columnList = "shift_assignment_id")
})
public class FuelTestingRecordEntity extends BaseEntity {

    @Id
    @GeneratedValue
    @UuidGenerator
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "station_id", nullable = false)
    private StationEntity station;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "dispensing_point_id", nullable = false)
    private DispensingPointEntity dispensingPoint;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "shift_assignment_id", nullable = false)
    private ShiftAssignmentEntity shiftAssignment;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "staff_profile_id", nullable = false)
    private StaffProfileEntity staffProfile;

    @Column(name = "business_date", nullable = false)
    private LocalDate businessDate;

    @Column(name = "authorized_liters", nullable = false, precision = 10, scale = 2)
    private BigDecimal authorizedLiters;

    @Column(name = "before_reading", nullable = false, precision = 14, scale = 2)
    private BigDecimal beforeReading;

    @Column(name = "before_image_url", nullable = false, length = 500)
    private String beforeImageUrl;

    @Column(name = "after_reading", nullable = false, precision = 14, scale = 2)
    private BigDecimal afterReading;

    @Column(name = "after_image_url", nullable = false, length = 500)
    private String afterImageUrl;

    @Column(name = "actual_liters", nullable = false, precision = 10, scale = 2)
    private BigDecimal actualLiters;

    @Column(name = "excess_liters", nullable = false, precision = 10, scale = 2)
    private BigDecimal excessLiters;

    @Column(name = "returned_to_tank_liters", nullable = false, precision = 10, scale = 2)
    private BigDecimal returnedToTankLiters;

    @Column(name = "reason", nullable = false, length = 300)
    private String reason;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "review_status", nullable = false, length = 40)
    private TestingReviewStatus reviewStatus;

    @Column(name = "reviewed_by_user_id")
    private UUID reviewedByUserId;

    @Column(name = "review_notes", length = 500)
    private String reviewNotes;

    @Column(name = "reviewed_at")
    private Instant reviewedAt;

    @Column(name = "tested_at", nullable = false)
    private Instant testedAt;

    /**
     * Litres left out of the sales amount. Only fuel that went back to the tank counts, and anything above the
     * station limit stays billable until the owner approves it.
     */
    public BigDecimal nonBillableLiters() {
        BigDecimal accepted = reviewStatus == TestingReviewStatus.WITHIN_LIMIT
                || reviewStatus == TestingReviewStatus.APPROVED ? actualLiters : actualLiters.min(authorizedLiters);
        return returnedToTankLiters.min(accepted);
    }
}
