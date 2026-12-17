package org.enggis.fuelcast.service.service;

import org.enggis.fuelcast.service.dto.request.TankerRequest;
import org.enggis.fuelcast.service.dto.response.TankerFleetResponse;
import org.enggis.fuelcast.service.dto.response.TankerResponse;
import org.enggis.fuelcast.service.enums.TankerStatus;

import java.util.UUID;

public interface TankerService {
    TankerFleetResponse getFleet(UUID distributorId, TankerStatus status, String search);
    TankerResponse addTanker(UUID distributorId, TankerRequest request);
    TankerResponse updateTanker(UUID distributorId, UUID tankerId, TankerRequest request);
    TankerResponse updateTankerStatus(UUID distributorId, UUID tankerId, TankerStatus status, String currentMission);
}

