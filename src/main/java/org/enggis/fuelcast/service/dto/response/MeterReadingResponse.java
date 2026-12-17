package org.enggis.fuelcast.service.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.enggis.fuelcast.service.enums.FuelType;
import org.enggis.fuelcast.service.enums.ReadingStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MeterReadingResponse {
    private UUID id;
    private UUID stationId;
    private String stationName;
    private UUID tankId;
    private String tankName;
    private UUID dispensingPointId;
    private String dispensingPointName;
    private FuelType fuelType;
    private UUID shiftAssignmentId;
    private UUID submittedByUserId;
    private BigDecimal openingOcrValue;
    private BigDecimal openingTotalizerLiters;
    private String openingImageUrl;
    private Instant openingCapturedAt;
    private BigDecimal closingOcrValue;
    private BigDecimal closingTotalizerLiters;
    private String closingImageUrl;
    private Instant closingCapturedAt;
    private BigDecimal consumedLiters;
    private boolean consumptionPosted;
    private ReadingStatus status;
    private boolean flaggedInconsistent;
    private String flagReason;
    private boolean canEdit;
    private Instant editExpiresAt;
    private int revisionNumber;
}

