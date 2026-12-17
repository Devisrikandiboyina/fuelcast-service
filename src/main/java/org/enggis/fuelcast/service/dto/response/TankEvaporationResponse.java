package org.enggis.fuelcast.service.dto.response;

import org.enggis.fuelcast.service.enums.EvaporationStatus;
import org.enggis.fuelcast.service.enums.FuelType;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/**
 * A tank's reconciliation for one date. Before anybody logs the dip, {@code id} and everything that needs the dip
 * are null and only the day's movements are filled in.
 */
public record TankEvaporationResponse(
        UUID id,
        UUID tankId,
        String tankName,
        FuelType fuelType,
        LocalDate businessDate,
        BigDecimal yesterdayClosingLiters,
        BigDecimal deliveriesReceivedLiters,
        BigDecimal meteredSalesLiters,
        BigDecimal testingReturnedLiters,
        BigDecimal expectedBookStockLiters,
        BigDecimal physicalDipLiters,
        BigDecimal physicalVarianceLiters,
        BigDecimal reportedEvaporationLiters,
        BigDecimal verifiedEvaporationLiters,
        BigDecimal stockDeductedLiters,
        BigDecimal pendingVerificationLiters,
        BigDecimal unexplainedLossLiters,
        EvaporationStatus status,
        /** Nozzles still open on this date: their sales are not in the metered figure yet. */
        int openNozzles,
        String reportedByName,
        boolean canVerify,
        String notes,
        String reviewNotes,
        Instant verifiedAt) {
}
