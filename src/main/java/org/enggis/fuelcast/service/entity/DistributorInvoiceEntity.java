package org.enggis.fuelcast.service.entity;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;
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
@Table(name = "distributor_invoices", indexes = {
        @Index(name = "idx_invoices_distributor", columnList = "distributor_id")
}, uniqueConstraints = {
        @UniqueConstraint(name = "uk_invoices_code_tenant", columnNames = {"invoice_code", "tenant_id"})
})
public class DistributorInvoiceEntity extends BaseEntity {

    @Id
    @GeneratedValue
    @UuidGenerator
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "invoice_code", nullable = false, length = 50)
    private String invoiceCode;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "distributor_id", nullable = false)
    private DistributorEntity distributor;

    @Column(name = "plan_tier", length = 40)
    private String planTier;

    @Column(name = "active_pumps", nullable = false)
    private int activePumps;

    @Column(name = "rate_per_pump", nullable = false, precision = 10, scale = 2)
    private BigDecimal ratePerPump;

    @Column(name = "subtotal_amount", nullable = false, precision = 14, scale = 2)
    private BigDecimal subtotalAmount;

    @Column(name = "gst_amount", nullable = false, precision = 14, scale = 2)
    private BigDecimal gstAmount;

    @Column(name = "total_amount", nullable = false, precision = 14, scale = 2)
    private BigDecimal totalAmount;

    @Column(name = "billing_month", length = 20)
    private String billingMonth;

    @Column(name = "due_date", nullable = false)
    private LocalDate dueDate;

    @Column(name = "payment_status", nullable = false, length = 30)
    @Builder.Default
    private String paymentStatus = "PENDING";

    @Column(name = "paid_at")
    private Instant paidAt;
}

