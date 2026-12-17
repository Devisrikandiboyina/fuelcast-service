package org.enggis.fuelcast.service.dto.response;

import java.util.List;
import java.util.UUID;

public record DutyPumpResponse(
        UUID pumpId,
        String pumpName,
        String pumpCode,
        List<DutyNozzleResponse> nozzles) {
}
