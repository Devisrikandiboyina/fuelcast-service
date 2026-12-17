package org.enggis.fuelcast.service.entity;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;
import org.enggis.fuelcast.service.enums.ShiftStatus;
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
@Table(name = "shift_assignments", indexes = {
        @Index(name = "idx_shift_assign_station_date", columnList = "station_id, shift_date"),
        @Index(name = "idx_shift_assign_staff", columnList = "staff_profile_id")
})
public class ShiftAssignmentEntity extends BaseEntity {

    @Id
    @GeneratedValue
    @UuidGenerator
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "station_id", nullable = false)
    private StationEntity station;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "shift_config_id", nullable = false)
    private ShiftConfigEntity shiftConfig;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "staff_profile_id", nullable = false)
    private StaffProfileEntity staffProfile;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "dispensing_point_id")
    private DispensingPointEntity dispensingPoint;

    @Column(name = "shift_date", nullable = false)
    private LocalDate shiftDate;

    @Column(name = "scheduled_start_at", nullable = false)
    private Instant scheduledStartAt;

    @Column(name = "scheduled_end_at", nullable = false)
    private Instant scheduledEndAt;

    @Column(name = "actual_start_at")
    private Instant actualStartAt;

    @Column(name = "actual_end_at")
    private Instant actualEndAt;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "status", nullable = false, length = 30)
    @Builder.Default
    private ShiftStatus status = ShiftStatus.SCHEDULED;

    @Column(name = "provisional_consumption_liters", precision = 12, scale = 2)
    @Builder.Default
    private BigDecimal provisionalConsumptionLiters = BigDecimal.ZERO;

    @Column(name = "notes", length = 500)
    private String notes;
}

