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
public class AdminDashboardResponse {
    private long totalDistributors;
    private long totalRetailers;
    private long totalStations;
    private long livePumpsCount;
    private long setupPumpsCount;
    private long inactivePumpsCount;
    private long offlinePumpsCount;
    private double readingsCompliancePercent;
    private long totalStaff;
    private long totalActiveUsers;
    private List<DistributorResponse> distributors;
    private List<StationResponse> failedSyncStations;
}
