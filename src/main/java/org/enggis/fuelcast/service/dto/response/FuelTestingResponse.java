package org.enggis.fuelcast.service.dto.response;

import org.enggis.fuelcast.service.enums.FuelType;
import org.enggis.fuelcast.service.enums.TestingReviewStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record FuelTestingResponse(
        UUID id,
        UUID dispensingPointId,
        String pointCode,
        String nozzleName,
        String pumpName,
        FuelType fuelType,
        String staffName,
        String shiftName,
        LocalDate businessDate,
        BigDecimal authorizedLiters,
        BigDecimal beforeReading,
        String beforeImageUrl,
        BigDecimal afterReading,
        String afterImageUrl,
        BigDecimal actualLiters,
        BigDecimal excessLiters,
        BigDecimal returnedToTankLiters,
        BigDecimal nonBillableLiters,
        String reason,
        TestingReviewStatus reviewStatus,
        String reviewNotes,
        Instant testedAt) {
}
