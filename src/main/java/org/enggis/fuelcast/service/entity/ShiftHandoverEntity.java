package org.enggis.fuelcast.service.entity;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;
import org.enggis.fuelcast.service.enums.HandoverStatus;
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
@Table(name = "shift_handovers", indexes = {
        @Index(name = "idx_handover_station_date", columnList = "station_id, business_date"),
        @Index(name = "idx_handover_station_in_date", columnList = "station_id, incoming_business_date"),
        @Index(name = "idx_handover_status", columnList = "status"),
        @Index(name = "idx_handover_point", columnList = "dispensing_point_id"),
        @Index(name = "idx_handover_out_reading", columnList = "outgoing_reading_id"),
        @Index(name = "idx_handover_in_reading", columnList = "incoming_reading_id")
})
public class ShiftHandoverEntity extends BaseEntity {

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
    @JoinColumn(name = "outgoing_shift_id", nullable = false)
    private ShiftAssignmentEntity outgoingShift;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "incoming_shift_id", nullable = false)
    private ShiftAssignmentEntity incomingShift;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "outgoing_staff_id", nullable = false)
    private StaffProfileEntity outgoingStaff;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "incoming_staff_id", nullable = false)
    private StaffProfileEntity incomingStaff;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "outgoing_reading_id")
    private MeterReadingEntity outgoingReading;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "incoming_reading_id")
    private MeterReadingEntity incomingReading;

    @Column(name = "business_date", nullable = false)
    private LocalDate businessDate;

    @Column(name = "incoming_business_date", nullable = false)
    private LocalDate incomingBusinessDate;

    @Column(name = "is_overnight_handover", nullable = false)
    @Builder.Default
    private boolean overnightHandover = false;

    @Column(name = "outgoing_ocr_value", precision = 14, scale = 2)
    private BigDecimal outgoingOcrValue;

    @Column(name = "outgoing_closing_liters", precision = 14, scale = 2)
    private BigDecimal outgoingClosingLiters;

    @Column(name = "outgoing_image_url", length = 500)
    private String outgoingImageUrl;

    @Column(name = "outgoing_submitted_at")
    private Instant outgoingSubmittedAt;

    @Column(name = "outgoing_confirmed", nullable = false)
    @Builder.Default
    private boolean outgoingConfirmed = false;

    @Column(name = "outgoing_confirmed_at")
    private Instant outgoingConfirmedAt;

    @Column(name = "incoming_ocr_value", precision = 14, scale = 2)
    private BigDecimal incomingOcrValue;

    @Column(name = "incoming_opening_liters", precision = 14, scale = 2)
    private BigDecimal incomingOpeningLiters;

    @Column(name = "incoming_image_url", length = 500)
    private String incomingImageUrl;

    @Column(name = "incoming_submitted_at")
    private Instant incomingSubmittedAt;

    @Column(name = "incoming_confirmed", nullable = false)
    @Builder.Default
    private boolean incomingConfirmed = false;

    @Column(name = "incoming_confirmed_at")
    private Instant incomingConfirmedAt;

    @Column(name = "discrepancy_liters", precision = 14, scale = 2)
    private BigDecimal discrepancyLiters;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    @Builder.Default
    private HandoverStatus status = HandoverStatus.PENDING;

    @Column(name = "discrepancy_reason", length = 500)
    private String discrepancyReason;

    @Column(name = "discrepancy_raised_at")
    private Instant discrepancyRaisedAt;

    @Column(name = "alert_id")
    private UUID alertId;

    @Column(name = "resolution_notes", length = 500)
    private String resolutionNotes;

    @Column(name = "resolved_by_user_id")
    private UUID resolvedByUserId;

    @Column(name = "resolved_by_name", length = 150)
    private String resolvedByName;

    @Column(name = "resolved_at")
    private Instant resolvedAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    @Column(name = "notes", length = 500)
    private String notes;
}

