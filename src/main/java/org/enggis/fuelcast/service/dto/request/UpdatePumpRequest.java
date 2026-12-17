package org.enggis.fuelcast.service.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class UpdatePumpRequest {

    @NotBlank(message = "Pump name is required")
    @Size(max = 120)
    private String pumpName;

    @Size(max = 120)
    private String manufacturer;

    @NotNull(message = "isActive is required")
    private Boolean isActive;
}
