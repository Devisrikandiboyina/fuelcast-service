package org.enggis.fuelcast.service.dto.response;

import org.enggis.fuelcast.service.enums.HandoverStatus;

import java.util.UUID;

public record NozzleHandoverResponse(
        UUID handoverId,
        HandoverStatus status,
        String incomingStaffName,
        String incomingShiftName,
        String discrepancyReason) {
}
