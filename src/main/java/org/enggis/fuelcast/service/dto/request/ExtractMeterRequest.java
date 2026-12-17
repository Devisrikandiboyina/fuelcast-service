package org.enggis.fuelcast.service.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class ExtractMeterRequest {

    @NotBlank(message = "Upload the meter photo first")
    @Size(max = 500)
    private String imageUrl;
}
