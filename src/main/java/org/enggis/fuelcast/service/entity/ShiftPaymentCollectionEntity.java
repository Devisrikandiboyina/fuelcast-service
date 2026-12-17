package org.enggis.fuelcast.service.entity;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.UuidGenerator;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/** One row per duty, attached to the first nozzle assignment of that duty. */
@EqualsAndHashCode(callSuper = true)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
@Entity
@Table(name = "shift_payment_collections", indexes = {
        @Index(name = "idx_payment_station_date", columnList = "station_id, business_date")
}, uniqueConstraints = {
        @UniqueConstraint(name = "uk_payment_assignment", columnNames = {"shift_assignment_id"})
})
public class ShiftPaymentCollectionEntity extends BaseEntity {

    @Id
    @GeneratedValue
    @UuidGenerator
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "station_id", nullable = false)
    private StationEntity station;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "shift_assignment_id", nullable = false)
    private ShiftAssignmentEntity shiftAssignment;

    @Column(name = "business_date", nullable = false)
    private LocalDate businessDate;

    @Column(name = "cash_amount", nullable = false, precision = 14, scale = 2)
    private BigDecimal cashAmount;

    @Column(name = "upi_amount", nullable = false, precision = 14, scale = 2)
    private BigDecimal upiAmount;

    @Column(name = "card_amount", nullable = false, precision = 14, scale = 2)
    private BigDecimal cardAmount;

    @Column(name = "total_collected", nullable = false, precision = 14, scale = 2)
    private BigDecimal totalCollected;

    @Column(name = "expected_sales_amount", precision = 14, scale = 2)
    private BigDecimal expectedSalesAmount;

    @Column(name = "payment_difference", precision = 14, scale = 2)
    private BigDecimal paymentDifference;

    @Column(name = "remarks", length = 500)
    private String remarks;
}
