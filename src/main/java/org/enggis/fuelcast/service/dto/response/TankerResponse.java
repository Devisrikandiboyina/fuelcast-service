package org.enggis.fuelcast.service.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.enggis.fuelcast.service.enums.TankerStatus;

import java.util.List;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TankerResponse {
    private UUID id;
    private UUID distributorId;
    private String registrationNumber;
    private int totalCapacityLiters;
    private List<Integer> compartmentsLiters;
    private String assignedDriverName;
    private String assignedDriverPhone;
    private TankerStatus status;
    private String currentMission;
    private boolean isActive;
}

