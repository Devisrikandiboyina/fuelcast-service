package org.enggis.fuelcast.service.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DataConnectionsResponse {
    private long autoSyncCount;
    private long manualWhatsappCount;
    private long csvBatchCount;
    private long offlineCount;
    private List<StationResponse> failedStations;
}

