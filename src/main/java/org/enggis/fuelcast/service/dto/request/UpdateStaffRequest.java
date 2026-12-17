package org.enggis.fuelcast.service.dto.request;

import lombok.Data;
import org.enggis.fuelcast.service.enums.ShiftType;

import java.util.UUID;

@Data
public class UpdateStaffRequest {
    private UUID stationId;
    private String firstName;
    private String lastName;
    private String phoneNumber;
    private String designation;
    private ShiftType preferredShiftType;
    private String emergencyContact;
    private Boolean isBunkManager;
    private Boolean grantCorrectionApproval;
    private Boolean grantTankDip;
    private Boolean isActive;
}

