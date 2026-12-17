package org.enggis.fuelcast.service.dto.request;

import lombok.Data;

@Data
public class ConfirmHandoverRequest {
    /**
     * Optional party indicator ("OUTGOING" or "INCOMING") when the same user is assigned
     * to both shifts or when a manager/admin confirms on behalf of a party.
     */
    private String party;
    private String notes;
}

