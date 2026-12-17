package org.enggis.fuelcast.service.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class HolidaySurgeRuleResponse {
    private UUID id;
    private String eventName;
    private LocalDate startDate;
    private LocalDate endDate;
    private double demandMultiplier;
    private String scope;
    private String fuelTypes;
    private boolean isActive;
}

