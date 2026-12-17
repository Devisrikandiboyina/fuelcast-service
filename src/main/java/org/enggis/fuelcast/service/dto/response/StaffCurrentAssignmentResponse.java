package org.enggis.fuelcast.service.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.enggis.fuelcast.service.enums.ShiftStatus;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StaffCurrentAssignmentResponse {
    private UUID shiftConfigId;
    private String shiftName;
    private LocalDate shiftDate;
    private ShiftStatus status;
    private List<String> dispensingUnitNames;
    private List<String> dispensingPointNames;
}
