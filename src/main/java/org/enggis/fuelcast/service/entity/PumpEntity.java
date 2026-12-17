package org.enggis.fuelcast.service.entity;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.UuidGenerator;

import java.util.UUID;

@EqualsAndHashCode(callSuper = true)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
@Entity
@Table(name = "pumps", uniqueConstraints = {
        @UniqueConstraint(name = "uk_pump_name_station", columnNames = {"station_id", "pump_name"})
})
public class PumpEntity extends BaseEntity {

    @Id
    @GeneratedValue
    @UuidGenerator
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "station_id", nullable = false)
    private StationEntity station;

    @Column(name = "pump_code", nullable = false, length = 60)
    private String pumpCode;

    @Column(name = "pump_name", nullable = false, length = 120)
    private String pumpName;

    @Column(name = "manufacturer", length = 120)
    private String manufacturer;

    @Column(name = "is_active", nullable = false)
    @Builder.Default
    private boolean isActive = true;
}
