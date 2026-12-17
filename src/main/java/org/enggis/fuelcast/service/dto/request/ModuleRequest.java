package org.enggis.fuelcast.service.dto.request;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class ModuleRequest {

    @NotBlank(message = "Module key is required")
    private String moduleKey;

    @NotBlank(message = "Module name is required")
    private String name;

    private String routePath;

    private String icon;

    private int displayOrder;

    private String description;

    private Boolean isActive = true;
}

