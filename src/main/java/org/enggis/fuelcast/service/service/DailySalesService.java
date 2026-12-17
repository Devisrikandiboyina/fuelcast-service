package org.enggis.fuelcast.service.service;

import org.enggis.fuelcast.service.dto.response.DailySalesSummaryResponse;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface DailySalesService {
    void evaluateAndFinalizeIfAllShiftsCompleted(UUID stationId, LocalDate businessDate);
    void recalculateIfPresent(UUID stationId, LocalDate businessDate);
    DailySalesSummaryResponse recalculateDailySales(UUID stationId, LocalDate businessDate);
    DailySalesSummaryResponse finalizeDailySales(UUID stationId, LocalDate businessDate);
    DailySalesSummaryResponse getDailySales(UUID stationId, LocalDate businessDate);
    List<DailySalesSummaryResponse> getDailySalesHistory(UUID stationId, LocalDate startDate, LocalDate endDate);
}

