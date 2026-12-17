package org.enggis.fuelcast.service.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import lombok.Data;
import org.enggis.fuelcast.service.enums.TankerStatus;

import java.util.List;

@Data
public class TankerRequest {

    @NotBlank(message = "Registration number is required")
    private String registrationNumber;

    @Positive(message = "Total capacity must be positive")
    private int totalCapacityLiters;

    private List<Integer> compartmentsLiters;

    private String assignedDriverName;
    private String assignedDriverPhone;
    private TankerStatus status = TankerStatus.AVAILABLE;
    private String currentMission;
}

