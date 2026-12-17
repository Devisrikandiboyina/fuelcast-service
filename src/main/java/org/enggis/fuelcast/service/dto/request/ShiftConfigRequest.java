package org.enggis.fuelcast.service.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import org.enggis.fuelcast.service.enums.ShiftType;

import java.time.LocalTime;

@Data
public class ShiftConfigRequest {

    @NotBlank(message = "Shift name is required")
    private String name;

    @NotNull(message = "Shift type is required")
    private ShiftType shiftType;

    @NotNull(message = "Start time is required")
    private LocalTime startTime;

    @NotNull(message = "End time is required")
    private LocalTime endTime;
}

