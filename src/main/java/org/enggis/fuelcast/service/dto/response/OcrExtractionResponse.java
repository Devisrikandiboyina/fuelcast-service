package org.enggis.fuelcast.service.dto.response;

import java.math.BigDecimal;
import java.util.UUID;

public record OcrExtractionResponse(
        UUID extractionId,
        BigDecimal detectedValue,
        int confidence,
        boolean lowConfidence,
        String rawText,
        String imageUrl) {
}
