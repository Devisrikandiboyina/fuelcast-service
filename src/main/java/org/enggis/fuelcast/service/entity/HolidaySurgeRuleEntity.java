package org.enggis.fuelcast.service.entity;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.UuidGenerator;

import java.time.LocalDate;
import java.util.UUID;

@EqualsAndHashCode(callSuper = true)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
@Entity
@Table(name = "holiday_surge_rules")
public class HolidaySurgeRuleEntity extends BaseEntity {

    @Id
    @GeneratedValue
    @UuidGenerator
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "event_name", nullable = false, length = 150)
    private String eventName;

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    @Column(name = "end_date", nullable = false)
    private LocalDate endDate;

    @Column(name = "demand_multiplier", nullable = false)
    private double demandMultiplier;

    @Column(name = "scope", length = 100)
    @Builder.Default
    private String scope = "City-wide";

    @Column(name = "fuel_types", length = 120)
    @Builder.Default
    private String fuelTypes = "Petrol & Diesel";

    @Column(name = "is_active", nullable = false)
    @Builder.Default
    private boolean isActive = true;
}

