package org.enggis.fuelcast.service.dto.response;

import java.math.BigDecimal;

public record PaymentCollectionResponse(
        BigDecimal cashAmount,
        BigDecimal upiAmount,
        BigDecimal cardAmount,
        BigDecimal totalCollected,
        BigDecimal expectedSalesAmount,
        BigDecimal paymentDifference,
        String remarks) {
}
