package org.enggis.fuelcast.service.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import org.enggis.fuelcast.service.enums.DisputeCategory;
import org.enggis.fuelcast.service.enums.OrderUrgency;

import java.util.UUID;

@Data
public class CreateDisputeRequest {

    @NotNull(message = "Station ID is required")
    private UUID stationId;

    private UUID refillOrderId;

    @NotNull(message = "Category is required")
    private DisputeCategory category;

    private OrderUrgency severity = OrderUrgency.HIGH;

    @NotBlank(message = "Description is required")
    private String description;

    private String retailerRequestedAction;
}

