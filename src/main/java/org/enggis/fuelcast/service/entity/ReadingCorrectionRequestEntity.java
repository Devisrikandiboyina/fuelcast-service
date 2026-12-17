package org.enggis.fuelcast.service.entity;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;
import org.enggis.fuelcast.service.enums.CorrectionStatus;
import org.enggis.fuelcast.service.enums.ReadingType;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UuidGenerator;
import org.hibernate.type.SqlTypes;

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
@Table(name = "reading_correction_requests", indexes = {
        @Index(name = "idx_correction_reading", columnList = "meter_reading_id"),
        @Index(name = "idx_correction_station", columnList = "station_id"),
        @Index(name = "idx_correction_status", columnList = "status")
})
public class ReadingCorrectionRequestEntity extends BaseEntity {

    @Id
    @GeneratedValue
    @UuidGenerator
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "meter_reading_id", nullable = false)
    private MeterReadingEntity meterReading;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "station_id", nullable = false)
    private StationEntity station;

    @Column(name = "requester_user_id", nullable = false)
    private UUID requesterUserId;

    @Column(name = "requester_name", length = 150)
    private String requesterName;

    @Column(name = "original_opening_liters", precision = 14, scale = 2)
    private BigDecimal originalOpeningLiters;

    @Column(name = "original_closing_liters", precision = 14, scale = 2)
    private BigDecimal originalClosingLiters;

    @Column(name = "proposed_opening_liters", precision = 14, scale = 2)
    private BigDecimal proposedOpeningLiters;

    @Column(name = "proposed_closing_liters", precision = 14, scale = 2)
    private BigDecimal proposedClosingLiters;

    @Column(name = "reason", nullable = false, length = 600)
    private String reason;

    @Column(name = "evidence_image_url", length = 500)
    private String evidenceImageUrl;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "status", nullable = false, length = 30)
    @Builder.Default
    private CorrectionStatus status = CorrectionStatus.PENDING;

    @Column(name = "approver_user_id")
    private UUID approverUserId;

    @Column(name = "approver_name", length = 150)
    private String approverName;

    @Column(name = "review_notes", length = 500)
    private String reviewNotes;

    @Column(name = "reviewed_at")
    private Instant reviewedAt;

    @Column(name = "applied_opening_liters", precision = 14, scale = 2)
    private BigDecimal appliedOpeningLiters;

    @Column(name = "applied_closing_liters", precision = 14, scale = 2)
    private BigDecimal appliedClosingLiters;

    @Column(name = "applied_at")
    private Instant appliedAt;

    @Column(name = "edit_expires_at")
    private Instant editExpiresAt;

    public ReadingType readingType() {
        return proposedClosingLiters != null
                && (originalClosingLiters == null || proposedClosingLiters.compareTo(originalClosingLiters) != 0)
                        ? ReadingType.CLOSING : ReadingType.OPENING;
    }

    /** An approval that ran out of time reads as EXPIRED even before anything updates the row. */
    public CorrectionStatus effectiveStatus() {
        return status == CorrectionStatus.APPROVED && editExpiresAt != null && editExpiresAt.isBefore(Instant.now())
                ? CorrectionStatus.EXPIRED : status;
    }

    public boolean isOpen() {
        CorrectionStatus current = effectiveStatus();
        return current == CorrectionStatus.PENDING || current == CorrectionStatus.APPROVED;
    }
}
