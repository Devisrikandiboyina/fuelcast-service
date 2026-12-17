package org.enggis.fuelcast.service.dto.response;

import java.util.UUID;

public record PumpResponse(
        UUID id,
        String pumpCode,
        String pumpName,
        String manufacturer,
        boolean isActive) {
}
