package org.enggis.fuelcast.service.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.enggis.fuelcast.service.enums.SubscriptionPlan;

import java.math.BigDecimal;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RetailerResponse {
    private UUID id;
    private UUID distributorId;
    private String ownerName;
    private String businessName;
    private String phoneNumber;
    private String email;
    private String region;
    private String depotName;
    private SubscriptionPlan subscriptionPlan;
    private long activeStationsCount;
    private int maxStationsAllowed;
    private BigDecimal creditLimit;
    private String creditStatus;
    private UUID ownerUserId;
    private boolean isActive;
}

