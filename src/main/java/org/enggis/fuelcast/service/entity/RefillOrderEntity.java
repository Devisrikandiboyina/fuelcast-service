package org.enggis.fuelcast.service.entity;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;
import org.enggis.fuelcast.service.enums.FuelType;
import org.enggis.fuelcast.service.enums.OrderUrgency;
import org.enggis.fuelcast.service.enums.RefillOrderStatus;
import org.hibernate.annotations.UuidGenerator;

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
@Table(name = "refill_orders", indexes = {
        @Index(name = "idx_refill_orders_distributor", columnList = "distributor_id"),
        @Index(name = "idx_refill_orders_station", columnList = "station_id"),
        @Index(name = "idx_refill_orders_status", columnList = "status")
}, uniqueConstraints = {
        @UniqueConstraint(name = "uk_refill_orders_code_tenant", columnNames = {"order_code", "tenant_id"})
})
public class RefillOrderEntity extends BaseEntity {

    @Id
    @GeneratedValue
    @UuidGenerator
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "order_code", nullable = false, length = 50)
    private String orderCode;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "distributor_id", nullable = false)
    private DistributorEntity distributor;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "retailer_id", nullable = false)
    private RetailerEntity retailer;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "station_id", nullable = false)
    private StationEntity station;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "tank_id")
    private FuelTankEntity tank;

    @Enumerated(EnumType.STRING)
    @Column(name = "fuel_type", nullable = false, length = 30)
    private FuelType fuelType;

    @Column(name = "requested_quantity_liters", nullable = false, precision = 12, scale = 2)
    private BigDecimal requestedQuantityLiters;

    @Column(name = "approved_quantity_liters", precision = 12, scale = 2)
    private BigDecimal approvedQuantityLiters;

    @Column(name = "delivered_quantity_liters", precision = 12, scale = 2)
    private BigDecimal deliveredQuantityLiters;

    @Column(name = "variance_liters", precision = 12, scale = 2)
    private BigDecimal varianceLiters;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    @Builder.Default
    private RefillOrderStatus status = RefillOrderStatus.RETAILER_REQUEST;

    @Enumerated(EnumType.STRING)
    @Column(name = "urgency", nullable = false, length = 20)
    @Builder.Default
    private OrderUrgency urgency = OrderUrgency.NORMAL;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assigned_tanker_id")
    private TankerEntity assignedTanker;

    @Column(name = "scheduled_date")
    private LocalDate scheduledDate;

    @Column(name = "estimated_arrival_at")
    private Instant estimatedArrivalAt;

    @Column(name = "dispatched_at")
    private Instant dispatchedAt;

    @Column(name = "delivered_at")
    private Instant deliveredAt;

    @Column(name = "challan_number", length = 100)
    private String challanNumber;

    @Column(name = "challan_url", length = 500)
    private String challanUrl;

    @Column(name = "notes", length = 500)
    private String notes;
}

