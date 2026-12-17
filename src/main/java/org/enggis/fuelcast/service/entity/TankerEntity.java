package org.enggis.fuelcast.service.entity;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;
import org.enggis.fuelcast.service.converter.IntegerListJsonConverter;
import org.enggis.fuelcast.service.enums.TankerStatus;
import org.hibernate.annotations.UuidGenerator;

import java.util.List;
import java.util.UUID;

@EqualsAndHashCode(callSuper = true)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
@Entity
@Table(name = "tankers", indexes = {
        @Index(name = "idx_tankers_distributor", columnList = "distributor_id")
}, uniqueConstraints = {
        @UniqueConstraint(name = "uk_tankers_reg_tenant", columnNames = {"registration_number", "tenant_id"})
})
public class TankerEntity extends BaseEntity {

    @Id
    @GeneratedValue
    @UuidGenerator
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "distributor_id", nullable = false)
    private DistributorEntity distributor;

    @Column(name = "registration_number", nullable = false, length = 40)
    private String registrationNumber;

    @Column(name = "total_capacity_liters", nullable = false)
    private int totalCapacityLiters;

    @Column(name = "compartments_liters", columnDefinition = "TEXT")
    @Convert(converter = IntegerListJsonConverter.class)
    private List<Integer> compartmentsLiters;

    @Column(name = "assigned_driver_name", length = 120)
    private String assignedDriverName;

    @Column(name = "assigned_driver_phone", length = 50)
    private String assignedDriverPhone;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    @Builder.Default
    private TankerStatus status = TankerStatus.AVAILABLE;

    @Column(name = "current_mission", length = 255)
    private String currentMission;

    @Column(name = "is_active", nullable = false)
    @Builder.Default
    private boolean isActive = true;
}

