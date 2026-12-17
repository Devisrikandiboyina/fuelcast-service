package org.enggis.fuelcast.service.dto.request;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class CreateCorrectionRequest {

    private BigDecimal proposedOpeningLiters;
    private BigDecimal proposedClosingLiters;

    @NotBlank(message = "Correction reason is required")
    private String reason;

    private String evidenceImageUrl;
}

