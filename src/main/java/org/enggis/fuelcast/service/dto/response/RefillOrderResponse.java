package org.enggis.fuelcast.service.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.enggis.fuelcast.service.enums.FuelType;
import org.enggis.fuelcast.service.enums.OrderUrgency;
import org.enggis.fuelcast.service.enums.RefillOrderStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RefillOrderResponse {
    private UUID id;
    private String orderCode;
    private UUID distributorId;
    private UUID retailerId;
    private String retailerName;
    private UUID stationId;
    private String stationName;
    private String stationLocation;
    private UUID tankId;
    private FuelType fuelType;
    private BigDecimal requestedQuantityLiters;
    private BigDecimal approvedQuantityLiters;
    private BigDecimal deliveredQuantityLiters;
    private BigDecimal varianceLiters;
    private RefillOrderStatus status;
    private OrderUrgency urgency;
    private UUID assignedTankerId;
    private String assignedTankerRegistration;
    private LocalDate scheduledDate;
    private Instant estimatedArrivalAt;
    private Instant dispatchedAt;
    private Instant deliveredAt;
    private String challanNumber;
    private String challanUrl;
    private String notes;
    private Instant createdAt;
}

