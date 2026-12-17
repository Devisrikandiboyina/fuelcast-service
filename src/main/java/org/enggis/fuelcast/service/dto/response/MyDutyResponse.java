package org.enggis.fuelcast.service.dto.response;

import java.util.List;

public record MyDutyResponse(
        String staffName,
        String employeeCode,
        String stationName,
        boolean isBunkManager,
        StaffDutyResponse duty,
        List<ShiftHandoverResponse> incomingHandovers) {
}
