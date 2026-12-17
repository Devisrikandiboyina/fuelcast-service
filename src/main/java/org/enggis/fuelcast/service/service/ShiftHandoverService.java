package org.enggis.fuelcast.service.service;

import org.enggis.fuelcast.service.dto.request.*;
import org.enggis.fuelcast.service.dto.response.ShiftHandoverResponse;
import org.enggis.fuelcast.service.enums.HandoverStatus;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface ShiftHandoverService {

    ShiftHandoverResponse initiateHandover(InitiateHandoverRequest request);

    ShiftHandoverResponse submitOutgoingReading(UUID handoverId, HandoverOutgoingReadingRequest request);

    ShiftHandoverResponse submitIncomingReading(UUID handoverId, HandoverIncomingReadingRequest request);

    ShiftHandoverResponse confirmHandover(UUID handoverId, ConfirmHandoverRequest request);

    ShiftHandoverResponse resolveDiscrepancy(UUID handoverId, ResolveHandoverDiscrepancyRequest request);

    ShiftHandoverResponse getHandover(UUID handoverId);

    List<ShiftHandoverResponse> getMyHandovers();

    List<ShiftHandoverResponse> getStationHandovers(
            UUID stationId, HandoverStatus status, LocalDate date, UUID dispensingPointId, Boolean overnightOnly);

    /** Handovers the signed-in person still has to accept or dispute. */
    List<ShiftHandoverResponse> getAwaitingMyVerification();
}
