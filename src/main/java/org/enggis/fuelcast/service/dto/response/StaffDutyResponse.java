package org.enggis.fuelcast.service.dto.response;

import org.enggis.fuelcast.service.enums.ShiftStatus;
import org.enggis.fuelcast.service.enums.ShiftType;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record StaffDutyResponse(
        UUID dutyId,
        UUID stationId,
        String stationName,
        String staffName,
        String employeeCode,
        UUID shiftConfigId,
        String shiftName,
        ShiftType shiftType,
        boolean isOvernight,
        LocalDate businessDate,
        Instant scheduledStartAt,
        Instant scheduledEndAt,
        Instant actualStartAt,
        Instant actualEndAt,
        ShiftStatus status,
        List<DutyPumpResponse> pumps,
        DutyTotalsResponse totals,
        PaymentCollectionResponse payment,
        List<NextStaffResponse> nextStaff,
        BigDecimal authorizedTestingLiters) {
}
