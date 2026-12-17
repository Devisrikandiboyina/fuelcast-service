package org.enggis.fuelcast.service.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.enggis.fuelcast.service.enums.ShiftType;

import java.time.LocalTime;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ShiftConfigResponse {
    private UUID id;
    private UUID stationId;
    private String name;
    private ShiftType shiftType;
    private LocalTime startTime;
    private LocalTime endTime;
    private boolean isOvernight;
    private boolean isActive;
}

