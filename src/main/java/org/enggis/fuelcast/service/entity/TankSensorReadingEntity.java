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
@Table(name = "tank_sensor_readings", indexes = {
        @Index(name = "idx_sensor_tank_recorded", columnList = "tank_id, recorded_at"),
        @Index(name = "idx_sensor_station", columnList = "station_id")
})
public class TankSensorReadingEntity extends BaseEntity {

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

    @Column(name = "probe_code", length = 60)
    private String probeCode;

    @Column(name = "measured_volume_liters", nullable = false, precision = 12, scale = 2)
    private BigDecimal measuredVolumeLiters;

    @Column(name = "ullage_liters", precision = 12, scale = 2)
    private BigDecimal ullageLiters;

    @Column(name = "temperature_celsius")
    private Double temperatureCelsius;

    @Column(name = "water_level_mm")
    private Double waterLevelMm;

    @Column(name = "sensor_source", length = 50)
    @Builder.Default
    private String sensorSource = "ATG_SENSOR";

    @Column(name = "recorded_at", nullable = false)
    private Instant recordedAt;

    @Column(name = "raw_dip_mm", precision = 10, scale = 1)
    private BigDecimal rawDipMm;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "recorded_by_staff_id")
    private StaffProfileEntity recordedByStaff;
}
