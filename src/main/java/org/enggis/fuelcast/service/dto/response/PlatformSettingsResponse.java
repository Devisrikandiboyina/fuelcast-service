package org.enggis.fuelcast.service.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalTime;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PlatformSettingsResponse {
    private UUID id;
    private LocalTime morningOpeningTime;
    private LocalTime eveningClosingTime;
    private double criticalRedDays;
    private double warningAmberDays;
    private boolean mandatory2fa;
    private boolean newDeviceAlerts;
    private int autoSessionTimeoutMinutes;
}

