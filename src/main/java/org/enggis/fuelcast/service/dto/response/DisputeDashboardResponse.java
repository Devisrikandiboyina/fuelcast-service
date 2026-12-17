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
public class DisputeDashboardResponse {
    private int totalComplaints;
    private int actionRequiredCount;
    private int resolvedCount;
    private BigDecimal creditsCompensatedTotal;
    private List<DisputeTicketResponse> tickets;
}

