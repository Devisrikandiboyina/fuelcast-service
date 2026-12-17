package org.enggis.fuelcast.service.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ForecastAccuracyResponse {
    private long monitoredStationsCount;
    private double globalAccuracyPercent;
    private double mapePercent;
    private double stockoutPreventionRatePercent;
    private String note;
}

