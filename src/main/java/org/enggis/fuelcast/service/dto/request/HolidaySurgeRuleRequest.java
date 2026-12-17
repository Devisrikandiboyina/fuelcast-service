package org.enggis.fuelcast.service.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDate;

@Data
public class HolidaySurgeRuleRequest {

    @NotBlank(message = "Event name is required")
    private String eventName;

    @NotNull(message = "Start date is required")
    private LocalDate startDate;

    @NotNull(message = "End date is required")
    private LocalDate endDate;

    @NotNull(message = "Demand multiplier is required")
    private Double demandMultiplier;

    private String scope = "City-wide";
    private String fuelTypes = "Petrol & Diesel";
}

