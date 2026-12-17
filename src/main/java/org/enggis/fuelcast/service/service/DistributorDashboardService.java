package org.enggis.fuelcast.service.service;

import org.enggis.fuelcast.service.dto.response.DistributorDashboardResponse;
import org.enggis.fuelcast.service.dto.response.OperationalAlertResponse;

import java.util.List;
import java.util.UUID;

public interface DistributorDashboardService {
    DistributorDashboardResponse getDashboard(UUID distributorId);
    DistributorDashboardResponse refreshDips(UUID distributorId);
    List<OperationalAlertResponse> getAlerts(UUID distributorId, Boolean resolved);
    OperationalAlertResponse resolveAlert(UUID distributorId, UUID alertId);
}

