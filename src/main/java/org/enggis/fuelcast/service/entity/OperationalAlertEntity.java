package org.enggis.fuelcast.service.entity;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;
import org.enggis.fuelcast.service.enums.AlertSeverity;
import org.hibernate.annotations.UuidGenerator;

import java.time.Instant;
import java.util.UUID;

@EqualsAndHashCode(callSuper = true)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
@Entity
@Table(name = "operational_alerts", indexes = {
        @Index(name = "idx_alerts_distributor", columnList = "distributor_id"),
        @Index(name = "idx_alerts_tank_resolved", columnList = "tank_id, resolved")
})
public class OperationalAlertEntity extends BaseEntity {

    @Id
    @GeneratedValue
    @UuidGenerator
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "distributor_id", nullable = false)
    private DistributorEntity distributor;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "station_id", nullable = false)
    private StationEntity station;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "tank_id")
    private FuelTankEntity tank;

    @Enumerated(EnumType.STRING)
    @Column(name = "severity", nullable = false, length = 20)
    private AlertSeverity severity;

    @Column(name = "channel", length = 30)
    @Builder.Default
    private String channel = "IN_APP";

    @Column(name = "title", nullable = false, length = 180)
    private String title;

    @Column(name = "message", nullable = false, length = 600)
    private String message;

    @Column(name = "resolved", nullable = false)
    @Builder.Default
    private boolean resolved = false;

    @Column(name = "resolved_at")
    private Instant resolvedAt;

    @Column(name = "category", length = 40)
    private String category;

    /** The record this alert is about, so that reviewing it also closes the alert. */
    @Column(name = "reference_id")
    private UUID referenceId;
}
