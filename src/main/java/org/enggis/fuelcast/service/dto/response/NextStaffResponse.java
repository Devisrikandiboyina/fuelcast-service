package org.enggis.fuelcast.service.dto.response;

import java.time.Instant;

public record NextStaffResponse(
        String staffName,
        String employeeCode,
        String shiftName,
        Instant scheduledStartAt) {
}
