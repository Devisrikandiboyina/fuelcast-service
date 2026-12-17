package org.enggis.fuelcast.service.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class OnboardDistributorRequest {

    @NotBlank(message = "Distributor company name is required")
    private String name;

    private String code;
    private String region;

    @NotBlank(message = "Contact person name is required")
    private String contactPerson;

    private String phoneNumber;

    @NotBlank(message = "Email is required")
    @Email(message = "Valid email is required")
    private String email;

    private String initialPassword;
    private boolean sendActivationEmail = false;
    private String planTier = "STANDARD";
    private Integer maxPumpsQuota = 40;
    private java.math.BigDecimal monthlyRatePerPump;
}

