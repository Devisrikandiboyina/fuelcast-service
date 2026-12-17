package org.enggis.fuelcast.service.dto.response;

import java.time.Instant;
import java.util.UUID;

public record NotificationResponse(
        UUID id,
        String title,
        String message,
        String link,
        boolean read,
        Instant createdAt) {
}
