package org.enggis.fuelcast.service.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class ReviewDecisionRequest {

    @Size(max = 500)
    private String reviewNotes;

    /** How long the staff member has to apply an approved correction. */
    @Min(5)
    @Max(240)
    private Integer editWindowMinutes;
}
