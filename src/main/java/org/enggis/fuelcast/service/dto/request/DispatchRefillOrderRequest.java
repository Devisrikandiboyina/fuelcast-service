package org.enggis.fuelcast.service.dto.request;

import lombok.Data;

import java.time.Instant;

@Data
public class DispatchRefillOrderRequest {
    private Instant estimatedArrivalAt;
    private String notes;
}

