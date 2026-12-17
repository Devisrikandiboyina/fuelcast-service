package org.enggis.fuelcast.service.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PhysicalReconciliationResponse {
    private UUID id;
    private UUID stationId;
    private UUID tankId;
    private String tankName;
    private BigDecimal calculatedVolumeLiters;
    private BigDecimal measuredDipLiters;
    private BigDecimal varianceLiters;
    private String status;
    private String notes;
    private UUID recordedByUserId;
    private Instant measuredAt;
}

