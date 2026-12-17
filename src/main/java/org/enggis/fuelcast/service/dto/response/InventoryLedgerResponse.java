package org.enggis.fuelcast.service.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.enggis.fuelcast.service.enums.LedgerMovementType;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InventoryLedgerResponse {
    private UUID id;
    private UUID stationId;
    private UUID tankId;
    private String tankName;
    private LedgerMovementType movementType;
    private BigDecimal quantityDeltaLiters;
    private BigDecimal balanceAfterLiters;
    private UUID referenceId;
    private String notes;
    private Instant occurredAt;
}

