package org.enggis.fuelcast.service.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;
import org.enggis.fuelcast.service.enums.HandoverAction;

import java.util.UUID;

@Data
public class VerifyHandoverRequest {

    @NotNull(message = "Choose to accept the handover or report a discrepancy")
    private HandoverAction action;

    /** Photo of the meter as the incoming staff member found it. Required to report a discrepancy. */
    private UUID ocrExtractionId;

    @Size(max = 300)
    private String reason;
}
