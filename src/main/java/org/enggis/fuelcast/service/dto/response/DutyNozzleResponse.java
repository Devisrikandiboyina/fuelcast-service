package org.enggis.fuelcast.service.dto.response;

import org.enggis.fuelcast.service.enums.FuelType;
import org.enggis.fuelcast.service.enums.NozzleState;
import org.enggis.fuelcast.service.enums.ShiftStatus;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record DutyNozzleResponse(
        UUID assignmentId,
        UUID dispensingPointId,
        String pointCode,
        String name,
        FuelType fuelType,
        ShiftStatus assignmentStatus,
        NozzleState state,
        BigDecimal pricePerLiter,
        BigDecimal previousClosing,
        MeterReadingResponse reading,
        List<FuelTestingResponse> tests,
        BigDecimal dispensedLiters,
        BigDecimal testingLiters,
        BigDecimal billableLiters,
        BigDecimal expectedAmount,
        ReadingEditState openingEdit,
        ReadingEditState closingEdit,
        NozzleHandoverResponse handover) {
}
