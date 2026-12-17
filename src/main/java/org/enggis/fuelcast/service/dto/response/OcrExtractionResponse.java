package org.enggis.fuelcast.service.dto.response;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record OcrExtractionResponse(
        UUID extractionId,
        BigDecimal detectedValue,
        int confidence,
        boolean lowConfidence,
        String rawText,
        String imageUrl,
        /** Filled when the photo shows several readings and the person must choose theirs. */
        List<Option> readings,
        Integer selectedReading) {

    public record Option(String label, BigDecimal value, int confidence, boolean alreadyUsed) {
    }
}
