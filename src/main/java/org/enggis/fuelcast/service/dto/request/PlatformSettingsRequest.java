package org.enggis.fuelcast.service.dto.request;

import lombok.Data;

import java.time.LocalTime;

@Data
public class PlatformSettingsRequest {
    private LocalTime morningOpeningTime;
    private LocalTime eveningClosingTime;
    private Double criticalRedDays;
    private Double warningAmberDays;
    private Boolean mandatory2fa;
    private Boolean newDeviceAlerts;
    private Integer autoSessionTimeoutMinutes;
}

