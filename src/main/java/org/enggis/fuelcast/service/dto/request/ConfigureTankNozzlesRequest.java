package org.enggis.fuelcast.service.dto.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class ConfigureTankNozzlesRequest {

    @NotNull(message = "Nozzle count is required")
    @Min(value = 1, message = "At least 1 nozzle/point is required")
    private Integer nozzleCount;

    private String prefix;
}

