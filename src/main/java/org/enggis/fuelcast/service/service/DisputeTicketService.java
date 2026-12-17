package org.enggis.fuelcast.service.service;

import org.enggis.fuelcast.service.dto.request.CreateDisputeRequest;
import org.enggis.fuelcast.service.dto.request.ResolveDisputeRequest;
import org.enggis.fuelcast.service.dto.response.DisputeDashboardResponse;
import org.enggis.fuelcast.service.dto.response.DisputeTicketResponse;
import org.enggis.fuelcast.service.enums.DisputeCategory;
import org.enggis.fuelcast.service.enums.DisputeStatus;

import java.util.UUID;

public interface DisputeTicketService {
    DisputeDashboardResponse getDisputes(UUID distributorId, DisputeCategory category, DisputeStatus status, String search);
    DisputeTicketResponse createDispute(UUID distributorId, CreateDisputeRequest request);
    DisputeTicketResponse resolveDispute(UUID distributorId, UUID ticketId, ResolveDisputeRequest request);
}

