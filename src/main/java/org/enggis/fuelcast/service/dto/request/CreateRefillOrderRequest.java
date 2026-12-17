package org.enggis.fuelcast.service.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Data;
import org.enggis.fuelcast.service.enums.FuelType;
import org.enggis.fuelcast.service.enums.OrderUrgency;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

@Data
public class CreateRefillOrderRequest {

    @NotNull(message = "Station ID is required")
    private UUID stationId;

    private UUID tankId;

    @NotNull(message = "Fuel type is required")
    private FuelType fuelType;

    @NotNull(message = "Requested quantity is required")
    @Positive(message = "Requested quantity must be positive")
    private BigDecimal requestedQuantityLiters;

    private OrderUrgency urgency = OrderUrgency.NORMAL;

    private LocalDate scheduledDate;

    private String notes;
}

