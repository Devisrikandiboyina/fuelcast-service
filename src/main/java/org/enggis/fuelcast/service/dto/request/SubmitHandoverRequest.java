package org.enggis.fuelcast.service.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.UUID;

@Data
public class SubmitHandoverRequest {

    @NotNull(message = "Shift assignment ID is required")
    private UUID shiftAssignmentId;

    @NotNull(message = "Enter the payment collection")
    @Valid
    private PaymentCollectionRequest payment;
}
