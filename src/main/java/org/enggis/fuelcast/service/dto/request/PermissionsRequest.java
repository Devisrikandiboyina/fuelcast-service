package org.enggis.fuelcast.service.dto.request;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.util.UUID;

@Data
public class PermissionsRequest {

    @NotBlank(message = "Permission key is required")
    private String permissionKey;

    private String actionName;

    private String description;

    private String featureName;

    private UUID moduleId;

    private Boolean isActive = true;
}

