package org.enggis.fuelcast.service.entity;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;
import org.enggis.fuelcast.service.enums.SubscriptionPlan;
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
@Table(name = "retailers", indexes = {
        @Index(name = "idx_retailers_distributor", columnList = "distributor_id"),
        @Index(name = "idx_retailers_tenant", columnList = "tenant_id")
})
public class RetailerEntity extends BaseEntity {

    @Id
    @GeneratedValue
    @UuidGenerator
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "distributor_id", nullable = false)
    private DistributorEntity distributor;

    @Column(name = "owner_name", nullable = false, length = 150)
    private String ownerName;

    @Column(name = "business_name", nullable = false, length = 180)
    private String businessName;

    @Column(name = "phone_number", length = 50)
    private String phoneNumber;

    @Column(name = "email", nullable = false, length = 150)
    private String email;

    @Column(name = "region", length = 120)
    private String region;

    @Column(name = "depot_name", length = 150)
    private String depotName;

    @Enumerated(EnumType.STRING)
    @Column(name = "subscription_plan", nullable = false, length = 30)
    @Builder.Default
    private SubscriptionPlan subscriptionPlan = SubscriptionPlan.FREE;

    @Column(name = "max_stations_allowed", nullable = false)
    @Builder.Default
    private int maxStationsAllowed = 3;

    @Column(name = "credit_limit", precision = 15, scale = 2)
    @Builder.Default
    private BigDecimal creditLimit = BigDecimal.ZERO;

    @Column(name = "credit_status", length = 50)
    @Builder.Default
    private String creditStatus = "ACTIVE_CREDIT";

    @Column(name = "owner_user_id")
    private UUID ownerUserId;

    @Column(name = "is_active", nullable = false)
    @Builder.Default
    private boolean isActive = true;
}

