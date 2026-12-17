package org.enggis.fuelcast.service.dto.request;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDate;
import java.util.UUID;

@Data
public class AllocateTankerRequest {

    @NotNull(message = "Tanker ID is required")
    private UUID tankerId;

    private LocalDate scheduledDate;
}

