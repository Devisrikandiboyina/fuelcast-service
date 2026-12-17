package org.enggis.fuelcast.service.dto.request;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class ReviewCorrectionRequest {

    @NotNull(message = "approved flag is required")
    private Boolean approved;

    private String reviewNotes;

    private Integer editWindowMinutes = 30;
}

