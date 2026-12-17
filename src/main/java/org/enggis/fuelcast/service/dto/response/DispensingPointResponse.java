package org.enggis.fuelcast.service.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.enggis.fuelcast.service.enums.FuelType;

import java.math.BigDecimal;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DispensingPointResponse {
    private UUID id;
    private UUID stationId;
    private String stationName;
    private UUID tankId;
    private String tankName;
    private String pointCode;
    private String name;
    private String dispensingUnitName;
    private UUID pumpId;
    private String pumpCode;
    private FuelType fuelType;
    private BigDecimal currentTotalizerLiters;
    private boolean isActive;
}

