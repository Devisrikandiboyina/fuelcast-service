package org.enggis.fuelcast.service.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;
import java.util.UUID;

@Data
public class HandoverOutgoingReadingRequest {

    private UUID handoverId;
    private UUID outgoingShiftAssignmentId;
    private UUID incomingShiftAssignmentId;
    private UUID dispensingPointId;

    @NotNull(message = "OCR detected value is required")
    private BigDecimal ocrDetectedValue;

    @NotNull(message = "Closing totalizer value is required")
    private BigDecimal closingTotalizerLiters;

    @NotBlank(message = "Captured meter image URL is required")
    private String imageUrl;

    private Boolean confirm = false;
    private String notes;
}

