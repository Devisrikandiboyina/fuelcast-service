package org.enggis.fuelcast.service.dto.request;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;
import java.util.UUID;

@Data
public class ClosingReadingRequest {

    @NotNull(message = "Reading ID is required")
    private UUID readingId;

    /** The photo the server read. Staff must send this; the typed fields below are for owner and admin entries. */
    private UUID ocrExtractionId;

    private BigDecimal ocrDetectedValue;

    private BigDecimal closingTotalizerLiters;

    private String imageUrl;
}

