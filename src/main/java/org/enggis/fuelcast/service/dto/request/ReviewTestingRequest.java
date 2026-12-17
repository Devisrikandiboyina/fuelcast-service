package org.enggis.fuelcast.service.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class ReviewTestingRequest {

    @NotNull(message = "approved flag is required")
    private Boolean approved;

    @Size(max = 500)
    private String reviewNotes;
}
