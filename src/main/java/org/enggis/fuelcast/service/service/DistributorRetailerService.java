package org.enggis.fuelcast.service.service;

import org.enggis.fuelcast.service.dto.request.OnboardRetailerRequest;
import org.enggis.fuelcast.service.dto.response.RefillOrderResponse;
import org.enggis.fuelcast.service.dto.response.RetailerManagementResponse;
import org.enggis.fuelcast.service.dto.response.RetailerResponse;

import java.util.List;
import java.util.UUID;

public interface DistributorRetailerService {
    RetailerManagementResponse getRetailers(UUID distributorId, String search);
    RetailerResponse onboardRetailer(UUID distributorId, OnboardRetailerRequest request);
    RetailerResponse updateRetailer(UUID distributorId, UUID retailerId, OnboardRetailerRequest request);
    List<RefillOrderResponse> getRetailerRefills(UUID distributorId, UUID retailerId);
}

