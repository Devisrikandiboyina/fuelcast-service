package org.enggis.fuelcast.service.dto.request;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Data
public class CombineScheduleRequest {

    @NotEmpty(message = "Order IDs are required")
    private List<UUID> orderIds;

    @NotNull(message = "Tanker ID is required")
    private UUID tankerId;

    @NotNull(message = "Scheduled date is required")
    private LocalDate scheduledDate;
}

