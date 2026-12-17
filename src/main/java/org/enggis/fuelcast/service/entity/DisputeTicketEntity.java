package org.enggis.fuelcast.service.entity;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;
import org.enggis.fuelcast.service.enums.DisputeCategory;
import org.enggis.fuelcast.service.enums.DisputeStatus;
import org.enggis.fuelcast.service.enums.OrderUrgency;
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
@Table(name = "dispute_tickets", indexes = {
        @Index(name = "idx_disputes_distributor", columnList = "distributor_id"),
        @Index(name = "idx_disputes_status", columnList = "status")
}, uniqueConstraints = {
        @UniqueConstraint(name = "uk_disputes_code_tenant", columnNames = {"ticket_code", "tenant_id"})
})
public class DisputeTicketEntity extends BaseEntity {

    @Id
    @GeneratedValue
    @UuidGenerator
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "ticket_code", nullable = false, length = 50)
    private String ticketCode;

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
    @JoinColumn(name = "refill_order_id")
    private RefillOrderEntity refillOrder;

    @Column(name = "tanker_registration", length = 40)
    private String tankerRegistration;

    @Column(name = "driver_name", length = 120)
    private String driverName;

    @Column(name = "driver_phone", length = 50)
    private String driverPhone;

    @Enumerated(EnumType.STRING)
    @Column(name = "category", nullable = false, length = 30)
    private DisputeCategory category;

    @Enumerated(EnumType.STRING)
    @Column(name = "severity", nullable = false, length = 20)
    @Builder.Default
    private OrderUrgency severity = OrderUrgency.HIGH;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    @Builder.Default
    private DisputeStatus status = DisputeStatus.ACTION_REQUIRED;

    @Column(name = "description", length = 1000)
    private String description;

    @Column(name = "retailer_requested_action", length = 500)
    private String retailerRequestedAction;

    @Column(name = "justification_notes", length = 1000)
    private String justificationNotes;

    @Column(name = "credit_compensated", precision = 12, scale = 2)
    @Builder.Default
    private BigDecimal creditCompensated = BigDecimal.ZERO;

    @Column(name = "resolved_at")
    private Instant resolvedAt;

    @Column(name = "resolved_by_user_id")
    private UUID resolvedByUserId;
}

