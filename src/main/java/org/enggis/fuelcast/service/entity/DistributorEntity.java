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
@Table(name = "distributors", indexes = {
        @Index(name = "idx_distributors_tenant", columnList = "tenant_id")
})
public class DistributorEntity extends BaseEntity {

    @Id
    @GeneratedValue
    @UuidGenerator
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "name", nullable = false, length = 180)
    private String name;

    @Column(name = "code", length = 60)
    private String code;

    @Column(name = "region", length = 120)
    private String region;

    @Column(name = "contact_person", length = 120)
    private String contactPerson;

    @Column(name = "phone_number", length = 50)
    private String phoneNumber;

    @Column(name = "email", length = 150)
    private String email;

    @Column(name = "owner_user_id")
    private UUID ownerUserId;

    @Column(name = "plan_tier", length = 40)
    @Builder.Default
    private String planTier = "STANDARD";

    @Column(name = "max_pumps_quota", nullable = false)
    @Builder.Default
    private int maxPumpsQuota = 40;

    @Column(name = "monthly_rate_per_pump", precision = 10, scale = 2)
    @Builder.Default
    private java.math.BigDecimal monthlyRatePerPump = java.math.BigDecimal.valueOf(449);

    @Column(name = "is_active", nullable = false)
    @Builder.Default
    private boolean isActive = true;
}

