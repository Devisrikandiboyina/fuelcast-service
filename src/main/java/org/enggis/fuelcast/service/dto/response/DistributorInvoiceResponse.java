package org.enggis.fuelcast.service.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DistributorInvoiceResponse {
    private UUID id;
    private String invoiceCode;
    private UUID distributorId;
    private String distributorName;
    private String planTier;
    private int activePumps;
    private BigDecimal ratePerPump;
    private BigDecimal subtotalAmount;
    private BigDecimal gstAmount;
    private BigDecimal totalAmount;
    private String billingMonth;
    private LocalDate dueDate;
    private String paymentStatus;
    private Instant paidAt;
}

