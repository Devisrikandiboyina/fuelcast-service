package org.enggis.fuelcast.service.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.enggis.fuelcast.service.enums.DutyStatus;
import org.enggis.fuelcast.service.enums.ShiftType;

import java.time.LocalDate;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StaffProfileResponse {
    private UUID id;
    private UUID userId;
    private UUID retailerId;
    private UUID stationId;
    private String stationName;
    private String employeeCode;
    private String firstName;
    private String lastName;
    private String fullName;
    private String email;
    private String phoneNumber;
    private String designation;
    private ShiftType preferredShiftType;
    private String emergencyContact;
    private LocalDate joiningDate;
    private boolean isBunkManager;
    private boolean hasCorrectionApprovalPermission;
    private boolean hasTankDipPermission;
    private boolean isActive;
    private DutyStatus dutyStatus;
    private StaffCurrentAssignmentResponse currentAssignment;
}

