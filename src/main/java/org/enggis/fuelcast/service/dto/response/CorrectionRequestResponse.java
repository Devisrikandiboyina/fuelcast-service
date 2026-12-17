package org.enggis.fuelcast.service.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.enggis.fuelcast.service.enums.CorrectionStatus;
import org.enggis.fuelcast.service.enums.FuelType;
import org.enggis.fuelcast.service.enums.ReadingType;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CorrectionRequestResponse {
    private UUID id;
    private UUID meterReadingId;
    private UUID stationId;
    private String stationName;
    private UUID requesterUserId;
    private String requesterName;
    private ReadingType readingType;
    private String pumpName;
    private String nozzleCode;
    private String nozzleName;
    private FuelType fuelType;
    private String shiftName;
    private LocalDate businessDate;
    private BigDecimal ocrValue;
    private String meterImageUrl;
    private BigDecimal originalOpeningLiters;
    private BigDecimal originalClosingLiters;
    private BigDecimal proposedOpeningLiters;
    private BigDecimal proposedClosingLiters;
    private String reason;
    private String evidenceImageUrl;
    private CorrectionStatus status;
    private boolean canEdit;
    private UUID approverUserId;
    private String approverName;
    private String reviewNotes;
    private Instant createdAt;
    private Instant reviewedAt;
    private Instant editExpiresAt;
    private Instant appliedAt;
}

