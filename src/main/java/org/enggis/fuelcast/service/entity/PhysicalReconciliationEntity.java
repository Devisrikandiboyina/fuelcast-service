package org.enggis.fuelcast.service.entity;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;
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
@Table(name = "physical_reconciliations", indexes = {
        @Index(name = "idx_recon_station", columnList = "station_id"),
        @Index(name = "idx_recon_tank", columnList = "tank_id")
})
public class PhysicalReconciliationEntity extends BaseEntity {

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

    @Column(name = "calculated_volume_liters", nullable = false, precision = 12, scale = 2)
    private BigDecimal calculatedVolumeLiters;

    @Column(name = "measured_dip_liters", nullable = false, precision = 12, scale = 2)
    private BigDecimal measuredDipLiters;

    @Column(name = "variance_liters", nullable = false, precision = 12, scale = 2)
    private BigDecimal varianceLiters;

    @Column(name = "status", nullable = false, length = 30)
    private String status;

    @Column(name = "notes", length = 500)
    private String notes;

    @Column(name = "recorded_by_user_id", nullable = false)
    private UUID recordedByUserId;

    @Column(name = "measured_at", nullable = false)
    private Instant measuredAt;
}

