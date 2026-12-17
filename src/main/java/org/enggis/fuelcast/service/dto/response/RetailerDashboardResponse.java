package org.enggis.fuelcast.service.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RetailerDashboardResponse {
    private String businessName;
    private String subscriptionPlan;
    private long stationCount;
    private int maxStationsAllowed;
    private long activeStaffCount;
    private long openCorrectionRequestsCount;
    private long pendingRefillRequestsCount;
    private List<StationResponse> stations;
    private List<OperationalAlertResponse> activeAlerts;
}

