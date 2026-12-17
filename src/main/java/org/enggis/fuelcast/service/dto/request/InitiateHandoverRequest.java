package org.enggis.fuelcast.service.dto.request;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.UUID;

@Data
public class InitiateHandoverRequest {

    @NotNull(message = "Outgoing shift assignment ID is required")
    private UUID outgoingShiftAssignmentId;

    @NotNull(message = "Incoming shift assignment ID is required")
    private UUID incomingShiftAssignmentId;

    @NotNull(message = "Dispensing point ID is required")
    private UUID dispensingPointId;

    private String notes;
}

