package org.enggis.fuelcast.service.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.enggis.fuelcast.service.enums.ShiftStatus;
import org.enggis.fuelcast.service.enums.ShiftType;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ShiftAssignmentResponse {
    private UUID id;
    private UUID stationId;
    private String stationName;
    private UUID shiftConfigId;
    private String shiftName;
    private ShiftType shiftType;
    private boolean isOvernight;
    private UUID staffProfileId;
    private UUID staffUserId;
    private String staffName;
    private String employeeCode;
    private UUID dispensingPointId;
    private String dispensingPointName;
    private LocalDate shiftDate;
    private Instant scheduledStartAt;
    private Instant scheduledEndAt;
    private Instant actualStartAt;
    private Instant actualEndAt;
    private ShiftStatus status;
    private BigDecimal provisionalConsumptionLiters;
    private String notes;
}

