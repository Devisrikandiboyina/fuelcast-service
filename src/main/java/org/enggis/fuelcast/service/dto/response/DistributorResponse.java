package org.enggis.fuelcast.service.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DistributorResponse {
    private UUID id;
    private String name;
    private String code;
    private String region;
    private String contactPerson;
    private String phoneNumber;
    private String email;
    private UUID ownerUserId;
    private long retailerCount;
    private long stationCount;
    private String planTier;
    private int maxPumpsQuota;
    private java.math.BigDecimal monthlyRatePerPump;
    private java.math.BigDecimal monthlyRunRate;
    private boolean isActive;
}

