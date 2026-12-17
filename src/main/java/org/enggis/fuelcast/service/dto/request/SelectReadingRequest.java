package org.enggis.fuelcast.service.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.Data;

@Data
public class SelectReadingRequest {

    /** Position in the readings returned for the photo. The value itself is never accepted from the browser. */
    @NotNull(message = "Choose a reading")
    @PositiveOrZero
    private Integer reading;
}
