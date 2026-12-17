package org.enggis.fuelcast.service.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RefillScheduleResponse {
    private LocalDate startDate;
    private LocalDate endDate;
    private Map<LocalDate, List<RefillOrderResponse>> scheduleByDate;
    private List<OptimizationOpportunity> optimizationOpportunities;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class OptimizationOpportunity {
        private String title;
        private String description;
        private String city;
        private UUID suggestedTankerId;
        private String suggestedTankerRegistration;
        private int suggestedTankerCapacityLiters;
        private List<UUID> orderIds;
        private BigDecimal combinedVolumeLiters;
    }
}

