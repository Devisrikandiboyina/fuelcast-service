package org.enggis.fuelcast.service.entity;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;
import org.enggis.fuelcast.service.enums.ReadingType;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UuidGenerator;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** Immutable history of approved corrections. Rows are only ever inserted. */
@EqualsAndHashCode(callSuper = true)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
@Entity
@Table(name = "meter_reading_revisions", indexes = {
        @Index(name = "idx_revision_reading", columnList = "meter_reading_id")
})
public class MeterReadingRevisionEntity extends BaseEntity {

    @Id
    @GeneratedValue
    @UuidGenerator
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "meter_reading_id", nullable = false, updatable = false)
    private MeterReadingEntity meterReading;

    @Column(name = "correction_request_id", updatable = false)
    private UUID correctionRequestId;

    @Column(name = "revision_number", nullable = false, updatable = false)
    private int revisionNumber;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "reading_type", nullable = false, length = 40, updatable = false)
    private ReadingType readingType;

    @Column(name = "previous_value", nullable = false, precision = 14, scale = 2, updatable = false)
    private BigDecimal previousValue;

    @Column(name = "corrected_value", nullable = false, precision = 14, scale = 2, updatable = false)
    private BigDecimal correctedValue;

    @Column(name = "reason", length = 600, updatable = false)
    private String reason;

    @Column(name = "applied_by_user_id", nullable = false, updatable = false)
    private UUID appliedByUserId;

    @Column(name = "approved_by_user_id", updatable = false)
    private UUID approvedByUserId;

    @Column(name = "applied_at", nullable = false, updatable = false)
    private Instant appliedAt;
}
