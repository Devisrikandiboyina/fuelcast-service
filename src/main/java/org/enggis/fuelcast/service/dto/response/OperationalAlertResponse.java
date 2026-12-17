package org.enggis.fuelcast.service.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.enggis.fuelcast.service.enums.AlertSeverity;

import java.time.Instant;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OperationalAlertResponse {
    private UUID id;
    private UUID stationId;
    private String stationName;
    private UUID tankId;
    private String tankName;
    /** Empty for low-stock alerts, otherwise what the alert is about, e.g. FUEL_TESTING. */
    private String category;
    private AlertSeverity severity;
    private String channel;
    private String title;
    private String message;
    private boolean resolved;
    private Instant createdAt;
    private Instant resolvedAt;
}

