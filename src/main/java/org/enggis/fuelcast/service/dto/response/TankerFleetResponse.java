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
public class TankerFleetResponse {
    private int totalFleet;
    private int availableStandby;
    private int inTransit;
    private int depotLoading;
    private int driversOnDuty;
    private long activeFleetPayloadLiters;
    private List<TankerResponse> tankers;
}

