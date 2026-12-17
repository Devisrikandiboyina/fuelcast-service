package org.enggis.fuelcast.service.dto.request;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class ResolveDisputeRequest {

    @NotBlank(message = "Justification notes are required")
    private String justificationNotes;

    private BigDecimal creditCompensated = BigDecimal.ZERO;
}

