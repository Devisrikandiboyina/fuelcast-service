package org.enggis.fuelcast.service.dto.request;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class ReadingRevisionRequest {
    private BigDecimal correctedOpeningLiters;
    private BigDecimal correctedClosingLiters;
    private String evidenceImageUrl;
}

