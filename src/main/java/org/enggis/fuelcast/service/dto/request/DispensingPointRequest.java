package org.enggis.fuelcast.service.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;
import java.util.UUID;

@Data
public class DispensingPointRequest {

    @NotNull(message = "Tank ID is required")
    private UUID tankId;

    @NotBlank(message = "Point code is required")
    private String pointCode;

    @NotBlank(message = "Dispensing point name is required")
    private String name;

    private String dispensingUnitName;

    private BigDecimal initialTotalizerLiters = BigDecimal.ZERO;
}

