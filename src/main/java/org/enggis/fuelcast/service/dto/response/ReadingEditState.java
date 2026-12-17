package org.enggis.fuelcast.service.dto.response;

import org.enggis.fuelcast.service.enums.CorrectionStatus;
import org.enggis.fuelcast.service.enums.ReadingType;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** What the signed-in user may do with one reading. The API enforces the same rules on every write. */
public record ReadingEditState(
        ReadingType readingType,
        UUID requestId,
        CorrectionStatus requestStatus,
        BigDecimal approvedValue,
        String reviewNotes,
        Instant editExpiresAt,
        boolean canRequestEdit,
        boolean canEdit) {
}
