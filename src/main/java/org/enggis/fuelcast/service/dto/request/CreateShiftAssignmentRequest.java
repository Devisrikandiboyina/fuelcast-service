package org.enggis.fuelcast.service.dto.request;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDate;
import java.util.UUID;

@Data
public class CreateShiftAssignmentRequest {

    @NotNull(message = "Station ID is required")
    private UUID stationId;

    @NotNull(message = "Shift config ID is required")
    private UUID shiftConfigId;

    @NotNull(message = "Staff profile ID is required")
    private UUID staffProfileId;

    private UUID dispensingPointId;

    @NotNull(message = "Shift date is required")
    private LocalDate shiftDate;

    private String notes;
}

