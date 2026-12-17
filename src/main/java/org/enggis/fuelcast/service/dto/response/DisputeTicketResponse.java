package org.enggis.fuelcast.service.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.enggis.fuelcast.service.enums.DisputeCategory;
import org.enggis.fuelcast.service.enums.DisputeStatus;
import org.enggis.fuelcast.service.enums.OrderUrgency;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DisputeTicketResponse {
    private UUID id;
    private String ticketCode;
    private UUID distributorId;
    private UUID retailerId;
    private String retailerName;
    private String retailerPhone;
    private UUID stationId;
    private String stationName;
    private UUID refillOrderId;
    private String orderCode;
    private String tankerRegistration;
    private String driverName;
    private String driverPhone;
    private DisputeCategory category;
    private OrderUrgency severity;
    private DisputeStatus status;
    private String description;
    private String retailerRequestedAction;
    private String justificationNotes;
    private BigDecimal creditCompensated;
    private Instant createdAt;
    private Instant resolvedAt;
}

