package org.enggis.fuelcast.service.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RetailerManagementResponse {
    private int totalClients;
    private long retailPumpsConnected;
    private long freePlanCount;
    private long goldPlanCount;
    private long platinumPlanCount;
    private BigDecimal totalCreditLimit;
    private List<RetailerResponse> retailers;
}

