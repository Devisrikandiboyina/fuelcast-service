package org.enggis.fuelcast.service.dto.request;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Assigns one staff member to several nozzles (typically a whole pump) for a shift, all or nothing.
 */
@Data
public class CreateRosterAssignmentRequest {

    @NotNull(message = "Station ID is required")
    private UUID stationId;

    @NotNull(message = "Shift config ID is required")
    private UUID shiftConfigId;

    @NotNull(message = "Staff profile ID is required")
    private UUID staffProfileId;

    @NotEmpty(message = "Select at least one nozzle")
    @Size(max = 50, message = "Too many nozzles in one assignment")
    private List<@NotNull UUID> dispensingPointIds;

    @NotNull(message = "Shift date is required")
    private LocalDate shiftDate;

    @Size(max = 500, message = "Notes must be 500 characters or fewer")
    private String notes;
}
