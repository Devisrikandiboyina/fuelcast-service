package org.enggis.fuelcast.service.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;
import org.enggis.fuelcast.service.enums.SubscriptionPlan;

import java.math.BigDecimal;

@Data
public class OnboardRetailerRequest {

    @NotBlank(message = "Owner name is required")
    private String ownerName;

    @NotBlank(message = "Business name is required")
    private String businessName;

    private String phoneNumber;

    @NotBlank(message = "Email is required")
    @Email(message = "Valid email is required")
    private String email;

    private String region;
    private String depotName;
    private SubscriptionPlan subscriptionPlan = SubscriptionPlan.FREE;
    private Integer maxStationsAllowed;
    private BigDecimal creditLimit = BigDecimal.ZERO;
    private String creditStatus = "ACTIVE_CREDIT";
    private String initialPassword;
}

