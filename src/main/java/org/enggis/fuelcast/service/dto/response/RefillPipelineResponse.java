package org.enggis.fuelcast.service.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.enggis.fuelcast.service.enums.RefillOrderStatus;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RefillPipelineResponse {
    private BigDecimal activePipelineLiters;
    private int totalOrders;
    private Map<RefillOrderStatus, StageSummary> stageSummaries;
    private Map<RefillOrderStatus, List<RefillOrderResponse>> ordersByStage;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class StageSummary {
        private int count;
        private BigDecimal totalLiters;
    }
}

