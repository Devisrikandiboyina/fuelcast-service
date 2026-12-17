package org.enggis.fuelcast.service.dto.request;

import com.fasterxml.jackson.annotation.JsonAlias;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import org.enggis.fuelcast.service.enums.ShiftType;

import java.time.LocalDate;
import java.util.UUID;

@Data
public class OnboardStaffRequest {

    @NotNull(message = "Station ID is required")
    private UUID stationId;

    @NotBlank(message = "First name is required")
    private String firstName;

    private String lastName;

    @NotBlank(message = "Email is required")
    @Email(message = "Valid email is required")
    private String email;

    private String phoneNumber;

    private String employeeCode;

    private String designation = "Pump Attendant";

    private ShiftType preferredShiftType = ShiftType.MORNING;

    private String emergencyContact;

    private LocalDate joiningDate;

    @JsonAlias({"isBunkManager", "bunkManager"})
    private boolean bunkManager = false;

    /**
     * Explicit authority grant — bunk manager title alone does NOT grant approval access.
     */
    private boolean grantCorrectionApproval = false;
    private boolean grantTankDip = false;

    private String initialPassword;

    private boolean sendActivationEmail = false;
}

