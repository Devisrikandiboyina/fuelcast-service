package org.enggis.fuelcast.service.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.enggis.fuelcast.service.enums.FuelType;
import org.enggis.fuelcast.service.enums.HandoverStatus;
import org.enggis.fuelcast.service.enums.ShiftType;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ShiftHandoverResponse {
    private UUID id;
    private UUID stationId;
    private String stationName;

    private UUID dispensingPointId;
    private String dispensingPointCode;
    private String dispensingPointName;
    private FuelType fuelType;
    private String pumpName;
    private BigDecimal outgoingOpeningLiters;
    private BigDecimal outgoingDispensedLiters;

    private UUID outgoingShiftAssignmentId;
    private String outgoingShiftName;
    private ShiftType outgoingShiftType;
    private LocalDate outgoingBusinessDate;

    private UUID incomingShiftAssignmentId;
    private String incomingShiftName;
    private ShiftType incomingShiftType;
    private LocalDate incomingBusinessDate;

    private boolean overnightHandover;

    private UUID outgoingStaffProfileId;
    private UUID outgoingStaffUserId;
    private String outgoingStaffName;
    private String outgoingEmployeeCode;

    private UUID incomingStaffProfileId;
    private UUID incomingStaffUserId;
    private String incomingStaffName;
    private String incomingEmployeeCode;

    private UUID outgoingReadingId;
    private BigDecimal outgoingOcrValue;
    private BigDecimal outgoingClosingLiters;
    private String outgoingImageUrl;
    private Instant outgoingSubmittedAt;
    private boolean outgoingConfirmed;
    private Instant outgoingConfirmedAt;

    private UUID incomingReadingId;
    private BigDecimal incomingOcrValue;
    private BigDecimal incomingOpeningLiters;
    private String incomingImageUrl;
    private Instant incomingSubmittedAt;
    private boolean incomingConfirmed;
    private Instant incomingConfirmedAt;

    private BigDecimal discrepancyLiters;
    private HandoverStatus status;
    private String discrepancyReason;
    private Instant discrepancyRaisedAt;
    private UUID alertId;

    private String resolutionNotes;
    private UUID resolvedByUserId;
    private String resolvedByName;
    private Instant resolvedAt;
    private Instant completedAt;
    private String notes;
    private Instant createdAt;
}

