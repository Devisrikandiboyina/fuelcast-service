package org.enggis.fuelcast.service.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.UUID;

@Data
public class UserRequest {

    @NotBlank(message = "First name is required")
    private String firstName;

    private String lastName;

    private String phoneNumber;

    @NotBlank(message = "Email is required")
    @Email(message = "Valid email is required")
    private String email;

    @NotNull(message = "Role ID is required")
    private UUID roleId;

    private UUID distributorId;

    private UUID retailerId;

    private UUID assignedStationId;

    private boolean isBunkManager;

    private String password;

    private boolean sendActivationEmail = false;
}

