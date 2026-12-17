package org.enggis.fuelcast.service.entity;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;
import org.enggis.fuelcast.service.enums.ReadingStatus;
import org.hibernate.annotations.UuidGenerator;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@EqualsAndHashCode(callSuper = true)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
@Entity
@Table(name = "meter_readings", indexes = {
        @Index(name = "idx_meter_readings_shift", columnList = "shift_assignment_id"),
        @Index(name = "idx_meter_readings_point", columnList = "dispensing_point_id"),
        @Index(name = "idx_meter_readings_station", columnList = "station_id")
})
public class MeterReadingEntity extends BaseEntity {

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

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "dispensing_point_id", nullable = false)
    private DispensingPointEntity dispensingPoint;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "shift_assignment_id", nullable = false)
    private ShiftAssignmentEntity shiftAssignment;

    @Column(name = "submitted_by_user_id", nullable = false)
    private UUID submittedByUserId;

    @Column(name = "business_date", nullable = false)
    private java.time.LocalDate businessDate;

    @Column(name = "opening_ocr_value", precision = 14, scale = 2)
    private BigDecimal openingOcrValue;

    @Column(name = "opening_totalizer_liters", nullable = false, precision = 14, scale = 2)
    private BigDecimal openingTotalizerLiters;

    @Column(name = "opening_image_url", length = 500)
    private String openingImageUrl;

    @Column(name = "opening_captured_at")
    private Instant openingCapturedAt;

    @Column(name = "closing_ocr_value", precision = 14, scale = 2)
    private BigDecimal closingOcrValue;

    @Column(name = "closing_totalizer_liters", precision = 14, scale = 2)
    private BigDecimal closingTotalizerLiters;

    @Column(name = "closing_image_url", length = 500)
    private String closingImageUrl;

    @Column(name = "closing_captured_at")
    private Instant closingCapturedAt;

    @Column(name = "consumed_liters", precision = 14, scale = 2)
    private BigDecimal consumedLiters;

    @Column(name = "consumption_posted", nullable = false)
    @Builder.Default
    private boolean consumptionPosted = false;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    @Builder.Default
    private ReadingStatus status = ReadingStatus.OPENING_CAPTURED;

    @Column(name = "flagged_inconsistent", nullable = false)
    @Builder.Default
    private boolean flaggedInconsistent = false;

    @Column(name = "flag_reason", length = 500)
    private String flagReason;

    @Column(name = "can_edit", nullable = false)
    @Builder.Default
    private boolean canEdit = false;

    @Column(name = "approved_edit_user_id")
    private UUID approvedEditUserId;

    @Column(name = "edit_expires_at")
    private Instant editExpiresAt;

    @Column(name = "edit_used", nullable = false)
    @Builder.Default
    private boolean editUsed = false;

    @Column(name = "revision_number", nullable = false)
    @Builder.Default
    private int revisionNumber = 1;

    @Column(name = "opening_extraction_id")
    private UUID openingExtractionId;

    @Column(name = "closing_extraction_id")
    private UUID closingExtractionId;
}
