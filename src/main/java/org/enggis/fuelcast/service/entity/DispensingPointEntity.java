package org.enggis.fuelcast.service.entity;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;
import org.enggis.fuelcast.service.enums.FuelType;
import org.hibernate.annotations.UuidGenerator;

import java.math.BigDecimal;
import java.util.UUID;

@EqualsAndHashCode(callSuper = true)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
@Entity
@Table(name = "dispensing_points", indexes = {
        @Index(name = "idx_dispensing_points_station", columnList = "station_id"),
        @Index(name = "idx_dispensing_points_tank", columnList = "tank_id")
}, uniqueConstraints = {
        @UniqueConstraint(name = "uk_dispensing_point_code_station", columnNames = {"station_id", "point_code"})
})
public class DispensingPointEntity extends BaseEntity {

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

    @Column(name = "point_code", nullable = false, length = 60)
    private String pointCode;

    @Column(name = "name", nullable = false, length = 150)
    private String name;

    @Column(name = "dispensing_unit_name", length = 120)
    private String dispensingUnitName;

    @Enumerated(EnumType.STRING)
    @Column(name = "fuel_type", nullable = false, length = 30)
    private FuelType fuelType;

    @Column(name = "current_totalizer_liters", nullable = false, precision = 14, scale = 2)
    @Builder.Default
    private BigDecimal currentTotalizerLiters = BigDecimal.ZERO;

    @Column(name = "is_active", nullable = false)
    @Builder.Default
    private boolean isActive = true;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "pump_id")
    private PumpEntity pump;
}
