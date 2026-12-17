package org.enggis.fuelcast.service.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PermissionsResponse {

    private UUID id;
    private String permissionKey;
    private String actionName;
    private String featureName;
    private UUID moduleId;
    private String moduleKey;
    private String description;
    private boolean isActive;
    private boolean access;
}

